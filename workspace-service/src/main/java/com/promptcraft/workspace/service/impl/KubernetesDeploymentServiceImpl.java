package com.promptcraft.workspace.service.impl;

import com.promptcraft.workspace.dto.deploy.DeployResponse;
import com.promptcraft.workspace.service.DeploymentService;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.ExecListener;
import io.fabric8.kubernetes.client.dsl.ExecWatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@Slf4j
@RequiredArgsConstructor
public class KubernetesDeploymentServiceImpl implements DeploymentService {

    private final KubernetesClient kubernetesClient;
    private final StringRedisTemplate redisTemplate;

    @Value("${app.preview.namespace:promptcraft-apps}")
    private String namespace;

    @Value("${app.preview.domain:appforge.preview.byaniket.site}")
    private String previewDomain;

    @Value("${app.preview.proxy-port:8090}")
    private String proxyPort;

    private static final String POOL_LABEL = "status";
    private static final String PROJECT_LABEL = "project-id";
    private static final String IDLE = "idle";
    private static final String BUSY = "busy";
    private static final String SYNCER_CONTAINER = "syncer";
    private static final String RUNNER_CONTAINER = "runner";
    private static final String MINIO_ALIAS = "myminio";
    private static final String PROJECTS_BUCKET = "projects";
    private static final String DEV_SERVER_PORT = "5173";

    private static final long SYNC_TIMEOUT_SECONDS = 120;
    private static final long INSTALL_TIMEOUT_SECONDS = 300;
    private static final long SHORT_TIMEOUT_SECONDS = 30;
    private static final long DEV_SERVER_READY_TIMEOUT_SECONDS = 90;

    /** Safety net: a preview route disappears on its own if nobody refreshes it. */
    private static final Duration ROUTE_TTL = Duration.ofHours(6);

    @Override
    public DeployResponse deploy(Long projectId) {

        String domain = "project-" + projectId + "." + previewDomain;

        Pod existingPod = findActivePod(projectId);

        if (existingPod != null) {
            registerRoute(domain, existingPod.getMetadata().getName());
            return new DeployResponse(previewUrl(domain));
        }

        return claimAndStartNewPod(projectId, domain);
    }

    private DeployResponse claimAndStartNewPod(Long projectId, String domain) {

        Pod pod = kubernetesClient.pods().inNamespace(namespace)
                .withLabel(POOL_LABEL, IDLE)
                .list().getItems().stream()
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No idle runners available. Scale up the runner pool."));

        String podName = pod.getMetadata().getName();
        log.info("Claiming pod {} for project {}", podName, projectId);

        kubernetesClient.pods().inNamespace(namespace).withName(podName).edit(p -> {
            p.getMetadata().getLabels().put(POOL_LABEL, BUSY);
            p.getMetadata().getLabels().put(PROJECT_LABEL, projectId.toString());
            return p;
        });

        String initialSyncCmd = String.format(
                "rm -rf /app/* && mc mirror --overwrite %s/%s/%d/ /app/",
                MINIO_ALIAS, PROJECTS_BUCKET, projectId);
        execCommand(podName, SYNCER_CONTAINER, SYNC_TIMEOUT_SECONDS, "sh", "-c", initialSyncCmd);

        String watchCmd = String.format(
                "nohup mc mirror --overwrite --watch %s/%s/%d/ /app/ > /app/sync.log 2>&1 &",
                MINIO_ALIAS, PROJECTS_BUCKET, projectId);
        execCommand(podName, SYNCER_CONTAINER, SHORT_TIMEOUT_SECONDS, "sh", "-c", watchCmd);

        log.info("Installing dependencies for project {} ...", projectId);
        execCommand(podName, RUNNER_CONTAINER, INSTALL_TIMEOUT_SECONDS, "sh", "-c",
                "cd /app && npm install --no-audit --no-fund");

        log.info("Starting dev server for project {} ...", projectId);
        execCommand(podName, RUNNER_CONTAINER, SHORT_TIMEOUT_SECONDS, "sh", "-c",
                "cd /app && setsid nohup npm run dev -- --host 0.0.0.0 --port " + DEV_SERVER_PORT
                        + " > /app/dev.log 2>&1 < /dev/null &");

        waitForDevServer(podName, projectId);
        registerRoute(domain, podName);

        log.info("Deployment successful: {}", previewUrl(domain));
        return new DeployResponse(previewUrl(domain));
    }

    private String previewUrl(String domain) {
        return "http://" + domain + ":" + proxyPort;
    }

    private void waitForDevServer(String podName, Long projectId) {

        String command = "for i in $(seq 1 30); do "
                + "wget -qO- -T1 http://127.0.0.1:" + DEV_SERVER_PORT + " >/dev/null 2>&1 && { echo READY; exit 0; }; "
                + "sleep 1; "
                + "done; echo NOT_READY; tail -n 20 /app/dev.log";

        String output = execCommand(podName, RUNNER_CONTAINER, DEV_SERVER_READY_TIMEOUT_SECONDS,
                "sh", "-c", command);

        if (output.contains("READY")) {
            log.info("Dev server for project {} is responding on port {}", projectId, DEV_SERVER_PORT);
            return;
        }

        // Returning success here would show a URL that opens to a 502.
        log.error("Dev server for project {} did not respond in time. Last log lines:\n{}", projectId, output);
        throw new IllegalStateException(
                "The preview server did not start for project " + projectId + ": " + output);
    }

    private void registerRoute(String domain, String podName) {

        Pod pod = kubernetesClient.pods().inNamespace(namespace).withName(podName).get();
        String podIp = (pod != null && pod.getStatus() != null) ? pod.getStatus().getPodIP() : null;

        if (podIp == null) {
            throw new IllegalStateException(
                    "Pod " + podName + " has no IP yet; preview route was not registered");
        }

        try {
            redisTemplate.opsForValue().set("route:" + domain, podIp + ":" + DEV_SERVER_PORT, ROUTE_TTL);
            log.info("Registered preview route {} -> {}:{}", domain, podIp, DEV_SERVER_PORT);
        } catch (Exception e) {
            // A deploy without a route is not a successful deploy: the URL would
            // open to a 404 (or not resolve at all). Surface it instead of lying.
            log.error("Could not register preview route for {}: {}", domain, e.getMessage());
            throw new IllegalStateException(
                    "Preview route could not be registered; is Redis reachable?", e);
        }
    }

    Pod findActivePod(Long projectId) {
        return kubernetesClient.pods().inNamespace(namespace)
                .withLabel(PROJECT_LABEL, projectId.toString())
                .withLabel(POOL_LABEL, BUSY)
                .list().getItems().stream()
                .filter(pod -> pod.getStatus() != null && "Running".equals(pod.getStatus().getPhase()))
                .findFirst()
                .orElse(null);
    }

    private String execCommand(String podName, String container, long timeoutSeconds, String... command) {

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CompletableFuture<Void> finished = new CompletableFuture<>();

        try (ExecWatch ignored = kubernetesClient.pods().inNamespace(namespace).withName(podName)
                .inContainer(container)
                .writingOutput(output)
                .writingError(output)
                .usingListener(new ExecListener() {
                    @Override
                    public void onClose(int code, String reason) {
                        finished.complete(null);
                    }
                })
                .exec(command)) {

            if (command[command.length - 1].trim().endsWith("&")) {
                Thread.sleep(500);
            } else {
                finished.get(timeoutSeconds, TimeUnit.SECONDS);
            }

            return output.toString(StandardCharsets.UTF_8);
        } catch (TimeoutException e) {
            throw new RuntimeException("Timed out after " + timeoutSeconds + "s in pod " + podName, e);
        } catch (Exception e) {
            log.error("Exec failed in pod {} (container {})", podName, container, e);
            throw new RuntimeException("Pod execution failed", e);
        }
    }
}
