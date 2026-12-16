#!/usr/bin/env bash
# Supprime le cluster du bac à sable 1 (T10) et le certificat CA exporté.
#   ./scripts/arreter.sh
set -euo pipefail

# shellcheck source=SCRIPTDIR/commun.sh
source "$(dirname "${BASH_SOURCE[0]}")/commun.sh"

exiger_commande k3d "Installer k3d v5.9.0 : https://k3d.io/stable/#installation"

if k3d cluster get "${CLUSTER}" >/dev/null 2>&1; then
  info "Suppression du cluster ${CLUSTER}"
  k3d cluster delete "${CLUSTER}"
  ok "Cluster supprimé (la CA pme-ca et sa clé privée ont disparu avec lui)"
else
  info "Aucun cluster ${CLUSTER} : rien à supprimer"
fi

if [[ -f "${CA_FICHIER}" ]]; then
  rm -f -- "${CA_FICHIER}"
  ok "Fichier ${CA_FICHIER} supprimé"
fi
alerte "Si vous aviez importé pme-ca dans un navigateur ou le système, retirez-la maintenant :
    un nouveau démarrage crée une NOUVELLE CA, l'ancienne ne sert plus à rien."
