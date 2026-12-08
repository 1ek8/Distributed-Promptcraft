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
