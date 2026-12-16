# shellcheck shell=bash
# Fonctions et réglages partagés par demarrer.sh, verifier.sh et arreter.sh.
# Ce fichier est « sourcé », il ne s'exécute pas seul.

ICI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RACINE="$(dirname "${ICI}")"
export RACINE

# Le nom du cluster est fixé dans k3d/cluster.yaml.
CLUSTER="pme-t10"
CONTEXTE="k3d-${CLUSTER}"

# Ports publiés sur la machine (127.0.0.1). Modifiables si 80/443 sont déjà pris :
#   PME_HTTP_PORT=8080 PME_HTTPS_PORT=8443 ./scripts/demarrer.sh
export PME_HTTP_PORT="${PME_HTTP_PORT:-80}"
export PME_HTTPS_PORT="${PME_HTTPS_PORT:-443}"

# Certificat public de la CA locale, exporté par demarrer.sh.
export CA_FICHIER="${PME_CA_FILE:-${RACINE}/pme-ca.crt}"

export HOTE_DEMO="troc.pme.localhost"

info()   { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
ok()     { printf '\033[1;32m[OK]\033[0m %s\n' "$*"; }
alerte() { printf '\033[1;33m[ATTENTION]\033[0m %s\n' "$*" >&2; }
echec()  { printf '\033[1;31m[ÉCHEC]\033[0m %s\n' "$*" >&2; }
stop()   { echec "$*"; exit 1; }

# Toutes les commandes kubectl visent explicitement le contexte du bac à sable :
# impossible d'agir par erreur sur un autre cluster (règle : kubectl en local uniquement).
kc() { kubectl --context "${CONTEXTE}" "$@"; }

exiger_commande() {
  command -v "$1" >/dev/null 2>&1 || stop "Commande « $1 » introuvable. $2"
}

# Refuse de continuer si le contexte ne pointe pas vers un cluster local.
verifier_contexte_local() {
  local serveur
  serveur="$(kubectl config view -o jsonpath="{.clusters[?(@.name==\"${CONTEXTE}\")].cluster.server}")"
  case "${serveur}" in
    https://0.0.0.0:*|https://127.0.0.1:*|https://localhost:*|https://host.docker.internal:*) ;;
    *) stop "Le contexte ${CONTEXTE} pointe vers « ${serveur} », qui n'est pas un cluster local. Arrêt." ;;
  esac
}

# Vrai (code 0) si quelque chose écoute déjà sur 127.0.0.1:<port>.
port_occupe() {
  (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null
}

# Répète une commande jusqu'à réussite : attendre_que <essais> <pause_s> <commande...>
attendre_que() {
  local essais="$1" pause="$2" i
  shift 2
  for ((i = 1; i <= essais; i++)); do
    if "$@" >/dev/null 2>&1; then
      return 0
    fi
    sleep "${pause}"
  done
  return 1
}
