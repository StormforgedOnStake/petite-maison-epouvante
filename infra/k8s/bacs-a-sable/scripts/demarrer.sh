#!/usr/bin/env bash
# Bac à sable 1 (T10) : crée le cluster k3d « pme-t10 » et installe tout en une commande.
#   ./scripts/demarrer.sh
# Variables facultatives :
#   PME_HTTP_PORT / PME_HTTPS_PORT  ports hôte (80 / 443 par défaut)
#   PME_CERT_MANAGER_MANIFEST       chemin ou URL du manifeste cert-manager (hors ligne)
set -euo pipefail

# shellcheck source=SCRIPTDIR/commun.sh
source "$(dirname "${BASH_SOURCE[0]}")/commun.sh"

CERT_MANAGER_VERSION="v1.21.3"
CERT_MANAGER_MANIFEST="${PME_CERT_MANAGER_MANIFEST:-https://github.com/cert-manager/cert-manager/releases/download/${CERT_MANAGER_VERSION}/cert-manager.yaml}"

# --- 1. Prérequis ---------------------------------------------------------------------------
info "1/8 Vérification des prérequis"
exiger_commande docker  "Installer Docker : https://docs.docker.com/get-docker/"
exiger_commande k3d     "Installer k3d v5.9.0 : https://k3d.io/stable/#installation"
exiger_commande kubectl "Installer kubectl v1.37 : https://kubernetes.io/docs/tasks/tools/"
exiger_commande openssl "Installer OpenSSL (paquet « openssl »)."
exiger_commande curl    "Installer curl (paquet « curl »)."
docker info >/dev/null 2>&1 || stop "Docker ne répond pas : est-il démarré ?"
printf '    k3d     : %s\n' "$(k3d version | head -n 1)"
printf '    kubectl : %s\n' "$(kubectl version --client 2>/dev/null | head -n 1)"

# --- 2. Cluster k3d -------------------------------------------------------------------------
if k3d cluster get "${CLUSTER}" >/dev/null 2>&1; then
  info "2/8 Le cluster ${CLUSTER} existe déjà : il est réutilisé (./scripts/arreter.sh pour repartir de zéro)"
  k3d cluster start "${CLUSTER}" >/dev/null
else
  info "2/8 Création du cluster ${CLUSTER} (ports hôte ${PME_HTTP_PORT} et ${PME_HTTPS_PORT})"
  for port in "${PME_HTTP_PORT}" "${PME_HTTPS_PORT}"; do
    if port_occupe "${port}"; then
      stop "Le port ${port} est déjà utilisé. Relancer avec d'autres ports, par exemple :
    PME_HTTP_PORT=8080 PME_HTTPS_PORT=8443 ./scripts/demarrer.sh"
    fi
  done
  options_k3d=()
  # Kubernetes 1.35+ refuse par défaut les hôtes en cgroup v1 (vieux noyaux / vieux Docker).
  if [[ "$(docker info -f '{{.CgroupVersion}}' 2>/dev/null)" == "1" ]]; then
    alerte "Docker utilise cgroup v1 (obsolète) : kubelet est autorisé à démarrer quand même."
    options_k3d+=(--k3s-arg "--kubelet-arg=fail-cgroupv1=false@all:*")
  fi
  k3d cluster create --config "${RACINE}/k3d/cluster.yaml" "${options_k3d[@]}"
fi
verifier_contexte_local
attendre_que 60 2 kc get nodes || stop "L'API Kubernetes ne répond pas."
kc wait --for=condition=Ready nodes --all --timeout=180s >/dev/null
ok "Cluster prêt : $(kc get nodes --no-headers | wc -l | tr -d ' ') nœuds"

# --- 3. Traefik (bordure Z1) ----------------------------------------------------------------
info "3/8 Configuration de Traefik (redirection HTTPS, tableau de bord fermé)"
kc apply -f "${RACINE}/k3d/traefik-config.yaml"
kc label namespace kube-system pme.fr/zone=z1-bordure --overwrite >/dev/null
traefik_configure() {
  kc -n kube-system get deploy traefik -o jsonpath='{.spec.template.spec.containers[0].args}' \
    | grep -q 'redirections.entryPoint.to'
}
attendre_que 90 2 traefik_configure || stop "Traefik n'a pas pris la configuration (voir : kubectl -n kube-system logs job/helm-install-traefik)."
kc -n kube-system rollout status deploy/traefik --timeout=180s
ok "Traefik configuré"

# --- 4. Socle : namespaces, Pod Security, NetworkPolicies -----------------------------------
info "4/8 Socle : zones (namespaces), Pod Security Admission, NetworkPolicies"
kc apply -f "${RACINE}/socle/"

# --- 5. cert-manager ------------------------------------------------------------------------
info "5/8 Installation de cert-manager ${CERT_MANAGER_VERSION}"
kc apply -f "${CERT_MANAGER_MANIFEST}"
for d in cert-manager cert-manager-cainjector cert-manager-webhook; do
  kc -n cert-manager rollout status "deploy/${d}" --timeout=300s
done
ok "cert-manager démarré"

# --- 6. Chaîne TLS locale + objets Traefik --------------------------------------------------
info "6/8 Chaîne TLS locale (pme-selfsigned -> pme-ca -> pme-ca-issuer), TLSOption, en-têtes"
# Le webhook de cert-manager peut mettre quelques secondes à accepter les requêtes : on réessaie.
attendre_que 30 5 kc apply -f "${RACINE}/tls/" || stop "Impossible d'appliquer tls/ (webhook cert-manager ?)."
kc apply -f "${RACINE}/tls/"
kc -n cert-manager wait --for=condition=Ready certificate/pme-ca --timeout=120s
kc wait --for=condition=Ready clusterissuer/pme-ca-issuer --timeout=120s
ok "CA locale pme-ca émise"

# --- 7. Application de démonstration --------------------------------------------------------
info "7/8 Application de démonstration (pme-app) et Ingress https://${HOTE_DEMO}"
kc apply -f "${RACINE}/demo/"
kc -n pme-app rollout status deploy/demo-whoami --timeout=180s
attendre_que 30 2 kc -n pme-app get certificate troc-pme-localhost-tls \
  || stop "cert-manager n'a pas créé le certificat de l'Ingress."
kc -n pme-app wait --for=condition=Ready certificate/troc-pme-localhost-tls --timeout=120s
ok "Certificat de ${HOTE_DEMO} émis par pme-ca"

# --- 8. Export du certificat public de la CA ------------------------------------------------
info "8/8 Export du certificat public de la CA dans ${CA_FICHIER}"
kc -n cert-manager get secret pme-ca-secret -o jsonpath='{.data.tls\.crt}' \
  | openssl base64 -d -A > "${CA_FICHIER}"
openssl x509 -in "${CA_FICHIER}" -noout -subject -enddate -fingerprint -sha256

url="https://${HOTE_DEMO}"
[[ "${PME_HTTPS_PORT}" == "443" ]] || url="${url}:${PME_HTTPS_PORT}"
cat <<FIN

Bac à sable prêt.
  Démo      : ${url}/
  Vérifier  : ./scripts/verifier.sh
  Arrêter   : ./scripts/arreter.sh

Pour que le navigateur fasse confiance au certificat (facultatif, voir README §« Faire confiance
à la CA locale ») : importer ${CA_FICHIER} comme autorité de certification.
  - Firefox : Paramètres > Vie privée et sécurité > Certificats > Afficher les certificats >
              Autorités > Importer > cocher « Confirmer cette AC pour identifier des sites web ».
  - Linux (Chrome/Chromium) : certutil -d sql:\$HOME/.pki/nssdb -A -t "C,," -n pme-ca -i ${CA_FICHIER}
  - macOS : sudo security add-trusted-cert -d -r trustRoot -k /Library/Keychains/System.keychain ${CA_FICHIER}
  - Windows (PowerShell admin) : Import-Certificate -FilePath pme-ca.crt -CertStoreLocation Cert:\\LocalMachine\\Root
Sans import, utiliser : curl --cacert ${CA_FICHIER} ${url}/
Retirer cette CA du magasin de confiance après le bac à sable (arreter.sh le rappelle).
FIN
