package com.promptcraft.workspace.service.impl;

import com.promptcraft.workspace.dto.deploy.DeployResponse;
import com.promptcraft.workspace.service.DeploymentService;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.utils.Serialization;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Each preview gets its own pod. An init container mirrors the project from
 * MinIO, then the runner installs and starts Vite. The workspace only creates
 * the pod and waits for it to be ready, so it never has to exec into anything.
 */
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

    @Value("${app.preview.mc-image:us-central1-docker.pkg.dev/promptcraft-gke-1ek8/promptcraft/mc:latest}")
    private String mcImage;

    @Value("${app.preview.node-image:node:20-alpine}")
    private String nodeImage;

    @Value("${app.preview.minio-secret:minio-creds}")
    private String minioSecret;

    @Value("${app.preview.minio-host:minio.promptcraft-core.svc.cluster.local:9000}")
    private String minioHost;

    private static final String DEV_SERVER_PORT = "5173";
    private static final Duration ROUTE_TTL = Duration.ofHours(6);
    private static final int READY_ATTEMPTS = 60;
    private static final long READY_DELAY_MS = 5000;

    @Override
    public DeployResponse deploy(Long projectId) {

        String domain = "project-" + projectId + "." + previewDomain;
        String podName = "preview-" + projectId;

        Pod existing = kubernetesClient.pods().inNamespace(namespace).withName(podName).get();

        if (existing != null && isReady(existing)) {
            registerRoute(domain, podName);
            return new DeployResponse(previewUrl(domain));
        }

        if (existing != null) {
            log.info("Replacing preview pod {} for project {}", podName, projectId);
            kubernetesClient.pods().inNamespace(namespace).withName(podName).delete();
        }

        createPreviewPod(projectId);
        waitUntilReady(podName);
        registerRoute(domain, podName);

        log.info("Deployment successful: {}", previewUrl(domain));
        return new DeployResponse(previewUrl(domain));
    }

    private void createPreviewPod(Long projectId) {

        String template = readTemplate()
                .replace("{{projectId}}", projectId.toString())
                .replace("{{namespace}}", namespace)
                .replace("{{mcImage}}", mcImage)
                .replace("{{nodeImage}}", nodeImage)
                .replace("{{minioSecret}}", minioSecret)
                .replace("{{minioHost}}", minioHost);

        Pod pod = Serialization.unmarshal(template, Pod.class);
        kubernetesClient.pods().inNamespace(namespace).resource(pod).create();

        log.info("Created preview pod {} for project {}", pod.getMetadata().getName(), projectId);
    }

    private String readTemplate() {
        try {
            return new ClassPathResource("preview-pod.yaml").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Preview pod template is missing", e);
        }
    }

    private void waitUntilReady(String podName) {

        for (int attempt = 1; attempt <= READY_ATTEMPTS; attempt++) {

            Pod pod = kubernetesClient.pods().inNamespace(namespace).withName(podName).get();

            if (pod != null && isReady(pod)) {
                log.info("Preview pod {} is ready", podName);
                return;
            }

            if (pod != null && pod.getStatus() != null && "Failed".equals(pod.getStatus().getPhase())) {
                throw new IllegalStateException(
                        "Preview pod " + podName + " failed: " + pod.getStatus().getReason());
            }

            sleep(READY_DELAY_MS);
        }

        throw new IllegalStateException(
                "Preview pod " + podName + " did not become ready in time");
    }

    private boolean isReady(Pod pod) {
        return pod.getStatus() != null
                && "Running".equals(pod.getStatus().getPhase())
                && pod.getStatus().getConditions() != null
                && pod.getStatus().getConditions().stream()
                        .anyMatch(c -> "Ready".equals(c.getType()) && "True".equals(c.getStatus()));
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

    private String previewUrl(String domain) {
        return "http://" + domain + ":" + proxyPort;
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
