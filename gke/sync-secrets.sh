#!/usr/bin/env bash
# Copies the current Secret Manager values into the Kubernetes secrets the pods
# read at startup. No secret values live in git.
set -euo pipefail

PROJECT="${PROJECT:-promptcraft-gke-1ek8}"
CORE_NS="${CORE_NS:-promptcraft-core}"
PREVIEW_NS="${PREVIEW_NS:-promptcraft-apps}"

get() {
  gcloud secrets versions access latest --secret="$1" --project="$PROJECT"
}

kubectl -n "$CORE_NS" create secret generic promptcraft-secrets \
  --from-literal=JWT_SECRET="$(get promptcraft-jwt-secret)" \
  --from-literal=DB_PASSWORD="$(get promptcraft-db-password)" \
  --from-literal=STRIPE_TEST_SECRET_KEY="$(get promptcraft-stripe-secret)" \
  --from-literal=STRIPE_WEBHOOK_SECRET="$(get promptcraft-stripe-webhook)" \
  --from-literal=OPENCODE_API_KEY="$(get promptcraft-opencode-key)" \
  --from-literal=MINIO_ACCESS_KEY="$(get promptcraft-minio-access)" \
  --from-literal=MINIO_SECRET_KEY="$(get promptcraft-minio-secret)" \
  --dry-run=client -o yaml | kubectl apply -f -

# The preview pods live in their own namespace and only need the MinIO keys.
kubectl -n "$PREVIEW_NS" create secret generic minio-creds \
  --from-literal=MINIO_ACCESS_KEY="$(get promptcraft-minio-access)" \
  --from-literal=MINIO_SECRET_KEY="$(get promptcraft-minio-secret)" \
  --dry-run=client -o yaml | kubectl apply -f -

echo "secrets synced from Secret Manager into ${CORE_NS} and ${PREVIEW_NS}"
