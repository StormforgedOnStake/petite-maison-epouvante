#!/usr/bin/env bash
# Régénère la ConfigMap Kubernetes du realm à partir de la source unique infra/keycloak/realm-pme.json.
#   ./infra/keycloak/generer-configmap.sh            écrit le fichier
#   ./infra/keycloak/generer-configmap.sh --verifier échoue si le fichier versionné est périmé (CI)
set -euo pipefail
ICI="$(cd "$(dirname "$0")" && pwd)"
SOURCE="$ICI/realm-pme.json"
CIBLE="$ICI/../k8s/bacs-a-sable/keycloak/configmap-realm-pme.yaml"

generer() {
  echo "# FICHIER GÉNÉRÉ par infra/keycloak/generer-configmap.sh depuis infra/keycloak/realm-pme.json."
  echo "# Ne pas modifier à la main : modifier le JSON puis relancer le script."
  kubectl create configmap keycloak-realm-pme --namespace pme-app \
    --from-file=realm-pme.json="$SOURCE" --dry-run=client -o yaml \
  | sed '/creationTimestamp: null/d'
}

if [[ "${1:-}" == "--verifier" ]]; then
  diff -u "$CIBLE" <(generer) && echo "ConfigMap à jour."
else
  generer > "$CIBLE"
  echo "Écrit : $CIBLE"
fi
