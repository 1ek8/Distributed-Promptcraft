# GKE

Bootstrap (idempotent):

```bash
./gke/bootstrap.sh
```

It creates the project `promptcraft-gke-1ek8`, links billing, enables the
container/artifact APIs, creates the `promptcraft` Docker repository in
`us-central1`, creates a one-node `e2-standard-2` cluster in `us-central1-a` with
network policy enabled, and grants the node service account image pull access.

Costs: one node runs continuously; the zonal control plane is the free tier.
Destroy with:

```bash
gcloud container clusters delete promptcraft --zone=us-central1-a --quiet
```

Images live at `us-central1-docker.pkg.dev/promptcraft-gke-1ek8/promptcraft/<name>:<tag>`.

## Stateful services

`k8s/gke/infra.yaml` runs Postgres, MinIO, Kafka and Redis in the cluster:

```bash
kubectl apply -f k8s/namespace.yaml
kubectl -n promptcraft-core create secret generic promptcraft-secrets ...   # see docs/local-dev.md
kubectl apply -f k8s/gke/infra.yaml
```

GCE disks contain `lost+found`, which Postgres and Kafka refuse to use directly,
so Postgres writes to `.../pgdata` and Kafka to `/var/lib/kafka/data/kafka`.
The MinIO image is mirrored into this project's Artifact Registry because the
Docker Hub tags are not available.

## Application services

Images are built for amd64 and pushed directly (no local docker needed):

```bash
cd account-service
./mvnw -DskipTests compile jib:build \
  -Djib.from.platforms=linux/amd64 \
  -Djib.to.image=us-central1-docker.pkg.dev/promptcraft-gke-1ek8/promptcraft/account-service:gke
```

Then apply `k8s/gke/services.yaml`. The services use the `gke` profile from the
config repository, which points at `postgres`, `minio`, `kafka` and `redis`.
The one-node pool did not have enough CPU for every request, so the pool runs two
nodes.

## Previews

`k8s/gke/preview.yaml` exposes a wildcard proxy on a LoadBalancer and the
workspace creates one pod per preview: an init container mirrors the project
from MinIO, then the runner installs and starts Vite. The route lives in Redis as
`route:<host> -> <pod>:5173`.

The proxy IP is turned into a working hostname with sslip.io, so
`<project>.<ip-with-dashes>.sslip.io` resolves to the proxy without DNS access.
Set `PREVIEW_DOMAIN` and `PROXY_PORT` in the `preview-config` ConfigMap after the
proxy gets its IP.

## Ingress and TLS

A global static address keeps the entry point stable:

```bash
gcloud compute addresses create promptcraft-ip --global
gcloud compute addresses describe promptcraft-ip --global --format='value(address)'
```

`k8s/gke/ingress.yaml` serves `promptcraft.byaniket.site` and points at the
frontend service, which also proxies `/api` to the gateway. The frontend service
must be NodePort because GCE ingress does not use ClusterIP backends without NEGs.

The domain is proxied through Cloudflare. Two pieces live outside this repository:

- a proxied A record `promptcraft` pointing at the static address,
- an entry in the `appforge-proxy` Worker's `ORIGINS` map, because the zone's
  wildcard route `*byaniket.site/*` otherwise answers every subdomain itself.

TLS uses a Cloudflare Origin Certificate for `promptcraft.byaniket.site`, stored
as the secret `promptcraft-origin-tls`, with the zone in Full (strict) mode. When
the secret changes, touch the ingress so the GCE controller rebuilds its cached
certificate.

Previews stay on sslip.io because a second-level wildcard
(`*.preview.byaniket.site`) is not covered by Universal SSL.

A cold preview deploy can take about two minutes. Cloudflare's proxy times out at 100
seconds, so the browser may see a 524 while the workspace still finishes and registers the
route.

## Network policies

`k8s/gke/network-policies.yaml` denies ingress by default, then allows the public UI and
preview proxy, the gateway, service-to-service calls, configuration, and the stateful
services. GKE enforces these; the kind CNI accepted them without enforcing.

## Secrets

Secret Manager holds the values; nothing secret is in git:

```
promptcraft-jwt-secret
promptcraft-db-password
promptcraft-stripe-secret
promptcraft-stripe-webhook
promptcraft-opencode-key
promptcraft-minio-access
promptcraft-minio-secret
```

Sync them into the Kubernetes secrets the pods read at startup:

```bash
./gke/sync-secrets.sh
```

It writes `promptcraft-secrets` in `promptcraft-core` and `minio-creds` in
`promptcraft-apps`. Re-run after rotating a value, then restart the deployments
that consume it.
