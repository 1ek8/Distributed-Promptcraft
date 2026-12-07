# Local development runbook

## Prerequisites

- JDK 21 (`/usr/libexec/java_home -v 21`); the shell default may be newer — use 21 for builds:
  `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`
- Docker Desktop running
- `kind` cluster named `promptcraft` (for preview deploy only)
- `kubectl` pointing at `kind-promptcraft`

## Infrastructure

```bash
# started containers (they do NOT auto-start after a Docker restart in practice)
docker start pgvector-db-promptcraft minio-promptcraft

# Kafka lives in the repo-root compose file (KRaft, single broker, no ZooKeeper)
docker compose up -d kafka
docker ps --format '{{.Names}} | {{.Status}}'
```

| Container | Port | Credentials |
|---|---|---|
| `pgvector-db-promptcraft` | 9010 | `user` / `password`, db `pgvector-test` (default) |
| `minio-promptcraft` | 9000 (api), 9001 (console) | `minioadmin` / `minioadmin123` |
| `kafka-promptcraft` | 29092 (host listener) | no auth, single broker |
| config-service | 8888 | serves `config-repo/*.yml` |
| discovery-service | 8761 | Eureka registry; `/eureka/apps` lists instances |
| api-gateway | 8080 | public entry point; `/api/v1/**`, edge JWT, CORS |
| kind node | — | cluster `promptcraft` |

### Databases (one per service)

```bash
docker exec pgvector-db-promptcraft psql -U user -d postgres -c "CREATE DATABASE promptcraft_account;"
docker exec pgvector-db-promptcraft psql -U user -d postgres -c "CREATE DATABASE promptcraft_workspace;"
```

### MinIO buckets

- `starter` must contain the folder `react-vite-tailwind-daisyui-starter/` (the project scaffold).
  It already exists in the local container.
- `projects` is where each project's files are copied to `projects/<projectId>/...`.

### Kafka

The broker listens on `29092` for the host and on `9092` for containers, which is why the
service configs point at `localhost:29092` rather than the usual `9092`.

```bash
docker exec kafka-promptcraft /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
docker exec kafka-promptcraft /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic file-storage-request-event --from-beginning
```

Topics are created at service startup from `NewTopic` beans in `common-lib`, so an empty
list before the first boot is normal.

A hand-published event must carry the Jackson type header, otherwise the consumer cannot
deserialize it and will retry it forever:

```bash
printf '__TypeId__:com.promptcraft.common.event.FileStoreRequestEvent\t{"projectId":6,"sagaId":"<uuid>","filePath":"src/App.tsx","content":"...","userId":2}\n' > /tmp/event.txt
docker exec -i kafka-promptcraft /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 --topic file-storage-request-event \
  --property parse.headers=true --property $'headers.delimiter=\t' < /tmp/event.txt
```

## Secrets

Repo-root `.env` (gitignored), loaded per service with `optional:file:../.env[.properties]`:

```
STRIPE_TEST_SECRET_KEY=sk_test_...
STRIPE_WEBHOOK_SECRET=whsec_...
```

Verify it is ignored: `git check-ignore -v .env`.

## Running services

Start the config server first: every service fetches its YAML from it at boot.

```bash
cd config-service     && ./mvnw spring-boot:run    # :8888 /            (config-repo/)
cd discovery-service  && ./mvnw spring-boot:run    # :8761 /eureka      (service registry)
cd account-service    && ./mvnw spring-boot:run    # :9050 /account
cd workspace-service  && ./mvnw spring-boot:run    # :9020 /workspace
cd intelligence-service && ./mvnw spring-boot:run  # :9030 /intelligence
cd api-gateway        && ./mvnw spring-boot:run    # :8080 (public entry point)
```

Clients only ever need `:8080`. The other ports are for services talking to each other.

Check the stack is alive:

```bash
curl -s -o /dev/null -w "gateway %{http_code}\n" localhost:8080/actuator/health
curl -s -o /dev/null -w "config  %{http_code}\n" localhost:8888/application/default
curl -s localhost:8761/eureka/apps | grep -o '<name>[A-Z-]*</name>' | sort -u
```

`config-service` serves `config-repo/application.yml` plus `config-repo/<service>.yml`.
It re-reads files per request, but a running consumer keeps the values it fetched at
startup, so restart the service to apply a change.

Each starts only if its database exists. Hibernate runs `ddl-auto: update`.

### Required port-forwards (local only)

Workspace runs on the host but Redis and the proxy live in the kind cluster:

```bash
kubectl -n promptcraft-apps port-forward svc/redis-service 6379:6379
kubectl -n promptcraft-apps port-forward svc/promptcraft-proxy-svc 8090:80
```

## Streaming through the gateway

Chat is SSE, so verify it through the entry point rather than a service port. The
first byte must arrive well before the response ends; if `ttfb` equals `total`,
something is buffering.

```bash
curl -sN -m 180 -X POST localhost:8080/api/v1/intelligence/chat/stream \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" \
  -d '{"projectId":6,"message":"count slowly to twenty"}' -o /dev/null \
  -w "ttfb=%{time_starttransfer}s total=%{time_total}s\n"
```

## Kubernetes (kind)

The services can also run inside the local kind cluster. Postgres, MinIO and
Kafka stay on the host; pods reach them through `host.docker.internal`.

Build and load one image per service (Apple Silicon needs the platform flag):

```bash
cd account-service
./mvnw -DskipTests compile jib:dockerBuild -Djib.from.platforms=linux/arm64
kind load docker-image promptcraft/account-service:dev --name promptcraft
```

Repeat for `workspace-service`, `intelligence-service`, `config-service` and
`api-gateway` (always `compile` before `jib:dockerBuild`; Jib packages
`target/classes` and does not compile for you).

Create the secret once, values from `.env`:

```bash
kubectl -n promptcraft-core create secret generic promptcraft-secrets \
  --from-literal=JWT_SECRET='my-jwt-secret-key-which-is-hopefully-256-bits-long' \
  --from-literal=DB_PASSWORD='password' \
  --from-literal=STRIPE_TEST_SECRET_KEY='...' \
  --from-literal=STRIPE_WEBHOOK_SECRET='...' \
  --from-literal=OPENCODE_API_KEY='...' \
  --from-literal=MINIO_ACCESS_KEY='minioadmin' \
  --from-literal=MINIO_SECRET_KEY='minioadmin123'
```

Apply and reach the gateway:

```bash
kubectl apply -f k8s/namespace.yaml -f k8s/rbac.yaml
kubectl apply -f k8s/config-service.yaml -f k8s/account-service.yaml \
  -f k8s/workspace-service.yaml -f k8s/intelligence-service.yaml -f k8s/api-gateway.yaml
kubectl -n promptcraft-core get pods
kubectl -n promptcraft-core port-forward svc/api-gateway 8081:80
curl localhost:8081/actuator/health
```

Inside the cluster the services use `http://<service>` names, Eureka is off, and
configuration comes from the git config repository.

### Ingress

The kind ingress controller needs the node label once:

```bash
kubectl label node promptcraft-control-plane ingress-ready=true
kubectl apply -f https://raw.githubusercontent.com/kubernetes/ingress-nginx/controller-v1.11.1/deploy/static/provider/kind/deploy.yaml
kubectl apply -f k8s/ingress.yaml
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8080:80
```

Send requests with `Host: promptcraft.local` (or add `127.0.0.1 promptcraft.local`
to `/etc/hosts`): `/` goes to the frontend image and `/api` to the gateway.

### Network policies

`k8s/network-policies.yaml` denies ingress by default and allows only the traffic
the services need. Kind's CNI accepts but does not enforce policies; GKE does
when network policy is enabled.

## Preview troubleshooting

The preview page opens but shows a Vite error overlay or stays blank:

1. Read the dev server log inside the project's runner pod:
   ```bash
   POD=$(kubectl -n promptcraft-apps get pods -l project-id=<id> -o jsonpath='{.items[0].metadata.name}')
   kubectl -n promptcraft-apps exec "$POD" -c runner -- tail -n 50 /app/dev.log
   ```
2. `Can't resolve '<package>'` means the project imports it but the generated
   `package.json` does not list it (the model once dropped `daisyui`, which
   `src/index.css` uses). Add the package, delete the runner pod so a fresh
   deploy re-syncs and reinstalls, then deploy again.
3. Remember the readiness check only asks Vite for the page; a failed CSS or JS
   transform still answers 200, so the deploy can be "successful" while the
   browser shows the overlay.

## Smoke tests

```bash
# account
curl -s -X POST localhost:9050/account/auth/signup \
  -H 'Content-Type: application/json' \
  -d '{"username":"a@b.com","name":"Aniket","password":"password123"}'

TOKEN=$(curl -s -X POST localhost:9050/account/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"a@b.com","password":"password123"}' \
  | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['token'])")

curl -s localhost:9050/account/auth/me -H "Authorization: Bearer $TOKEN"
curl -s localhost:9050/account/plans -H "Authorization: Bearer $TOKEN"

# workspace
curl -s -X POST localhost:9020/workspace/projects \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" \
  -d '{"name":"demo"}'

curl -s localhost:9020/workspace/projects -H "Authorization: Bearer $TOKEN"

# files (after creation, the starter template is copied)
curl -s "localhost:9020/workspace/projects/1/files" -H "Authorization: Bearer $TOKEN"
curl -s "localhost:9020/workspace/projects/1/files/content?path=index.html" -H "Authorization: Bearer $TOKEN"

# preview
curl -s -X POST localhost:9020/workspace/projects/1/deploy -H "Authorization: Bearer $TOKEN"
curl -s -H "Host: project-1.appforge.preview.byaniket.site" localhost:8090/
```

## Common failures

| Symptom | Cause | Fix |
|---|---|---|
| `APPLICATION FAILED TO START` … `Unable to determine Dialect` | Postgres container stopped | `docker start pgvector-db-promptcraft` |
| `required a bean of type RestClient.Builder` | RestClient auto-config starter absent | use `RestClient.builder()` (current approach) |
| `cannot access okhttp3.HttpUrl` | OkHttp 5 splits JVM classes | keep `okhttp` **and** `okhttp-jvm` deps |
| `no qualifying bean of type JwtAuthFilter` | common-lib auto-config not loaded | `./mvnw install` in `common-lib`, then rebuild service |
| `403` instead of `401` on protected endpoints | no authentication entry point configured | expected; filter denies unauthenticated requests |
| `401 Bad credentials` on login | user not in **this** service's database | seed/sign up against the right service |
| Preview 404 from proxy | Redis route missing | ensure port-forward is up and deploy registered `route:<host>` |
| Deploy says "No idle runners" | all runner pods claimed | `kubectl -n promptcraft-apps get pods -L status` |

## Compile-only checks

```bash
cd common-lib       && ./mvnw -q install -DskipTests
cd account-service  && ./mvnw -q compile
cd workspace-service && ./mvnw -q compile
```
