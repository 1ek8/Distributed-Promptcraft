#!/usr/bin/env bash
# Creates the GCP project resources for the GKE deployment. Safe to re-run.
set -euo pipefail

PROJECT="${PROJECT:-promptcraft-gke-1ek8}"
ZONE="${ZONE:-us-central1-a}"
REGION="${REGION:-us-central1}"
BILLING_ACCOUNT="${BILLING_ACCOUNT:-0104F0-98AA77-1973F6}"

gcloud config set project "$PROJECT" >/dev/null
gcloud config set compute/zone "$ZONE" >/dev/null

gcloud projects describe "$PROJECT" >/dev/null 2>&1 || \
  gcloud projects create "$PROJECT" --name="PromptCraft GKE"

gcloud billing projects describe "$PROJECT" >/dev/null 2>&1 || \
  gcloud billing projects link "$PROJECT" --billing-account="$BILLING_ACCOUNT"

gcloud services enable \
  container.googleapis.com \
  artifactregistry.googleapis.com \
  compute.googleapis.com \
  cloudresourcemanager.googleapis.com \
  iam.googleapis.com \
  --project "$PROJECT"

gcloud artifacts repositories describe promptcraft --location="$REGION" >/dev/null 2>&1 || \
  gcloud artifacts repositories create promptcraft \
    --repository-format=docker --location="$REGION" \
    --description="PromptCraft images"

gcloud container clusters describe promptcraft --zone="$ZONE" >/dev/null 2>&1 || \
  gcloud container clusters create promptcraft \
    --zone="$ZONE" --num-nodes=1 --machine-type=e2-standard-2 \
    --enable-network-policy

gcloud container clusters get-credentials promptcraft --zone="$ZONE"

# The node service account must be able to pull from Artifact Registry.
NODE_SA=$(gcloud container clusters describe promptcraft --zone="$ZONE" \
  --format='value(nodeConfig.serviceAccount)')
PROJECT_NUMBER=$(gcloud projects describe "$PROJECT" --format='value(projectNumber)')
if [ "$NODE_SA" = "default" ]; then
  NODE_SA="${PROJECT_NUMBER}-compute@developer.gserviceaccount.com"
fi
gcloud projects add-iam-policy-binding "$PROJECT" \
  --member="serviceAccount:${NODE_SA}" \
  --role="roles/artifactregistry.reader" >/dev/null

echo "cluster ready: $(gcloud container clusters describe promptcraft --zone="$ZONE" --format='value(status)')"
