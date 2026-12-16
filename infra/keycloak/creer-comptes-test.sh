#!/usr/bin/env bash
# Crée (ou réinitialise) les 6 comptes de test du realm « pme » via l'API d'administration Keycloak.
#
# BAC À SABLE UNIQUEMENT : ne jamais exécuter contre le realm de production.
#
# Variables d'environnement :
#   KC_URL              URL de Keycloak (défaut : http://localhost:8180, compose local)
#   KC_ADMIN            compte admin bootstrap du realm master (défaut : $KEYCLOAK_ADMIN de .env)
#   KC_ADMIN_PASSWORD   son mot de passe (défaut : $KEYCLOAK_ADMIN_PASSWORD de .env, ou Secret k8s)
#   KC_CACERT           (facultatif) CA à faire confiance pour HTTPS, ex. CA locale pme-ca en k3d
#   PME_MDP_<PSEUDO>    (facultatif) mot de passe imposé pour un compte, ex. PME_MDP_LUCIE_M.
#                       Absent : un mot de passe aléatoire est généré et affiché UNE seule fois.
#
# Les mots de passe ne sont jamais écrits sur disque ni passés en argument de commande : ils
# sont transmis à jq par une variable d'environnement limitée au processus jq (`VAR=... jq`,
# lue par `env.VAR`), puis à curl par l'entrée standard. Rien dans `ps`.
#
# Relancer le script est sans danger : un compte existant voit ses rôles complétés
# et son mot de passe réinitialisé (nouveau mot de passe affiché).

set -euo pipefail

KC_URL="${KC_URL:-http://localhost:8180}"
REALM="pme"
KC_ADMIN="${KC_ADMIN:-${KEYCLOAK_ADMIN:-}}"
KC_ADMIN_PASSWORD="${KC_ADMIN_PASSWORD:-${KEYCLOAK_ADMIN_PASSWORD:-}}"
: "${KC_ADMIN:?KC_ADMIN (ou KEYCLOAK_ADMIN) manquant : compte admin bootstrap}"
: "${KC_ADMIN_PASSWORD:?KC_ADMIN_PASSWORD (ou KEYCLOAK_ADMIN_PASSWORD) manquant}"

for outil in curl jq openssl; do
  command -v "$outil" >/dev/null || { echo "Outil requis absent : $outil" >&2; exit 1; }
done

CURL_OPTS=(--silent --show-error --fail-with-body)
if [[ -n "${KC_CACERT:-}" ]]; then
  CURL_OPTS+=(--cacert "$KC_CACERT")
fi

# Comptes : pseudonyme -> rôles de realm (référence S3, pseudonymes fictifs de L5).
declare -A ROLES=(
  [lucie_m]="membre"
  [marc_b]="membre"
  [zoe_k]="membre"
  [nadia_mod]="membre moderateur"
  [yann_mod]="membre moderateur"
  [admin_pme]="admin"
)
ORDRE=(lucie_m marc_b zoe_k nadia_mod yann_mod admin_pme)

# 1. Jeton d'administration (realm master, client admin-cli). Corps envoyé par stdin
#    (jq -j : sans retour à la ligne final, sinon il ferait partie du mot de passe).
JETON_ADMIN="$(
  PME_U="$KC_ADMIN" PME_P="$KC_ADMIN_PASSWORD" jq -jn \
     '"grant_type=password&client_id=admin-cli&username=\(env.PME_U|@uri)&password=\(env.PME_P|@uri)"' \
  | curl "${CURL_OPTS[@]}" -X POST "$KC_URL/realms/master/protocol/openid-connect/token" \
         -H 'Content-Type: application/x-www-form-urlencoded' --data-binary @- \
  | jq -r '.access_token'
)"
[[ -n "$JETON_ADMIN" && "$JETON_ADMIN" != "null" ]] || { echo "Échec de l'authentification admin" >&2; exit 1; }

api() { # api MÉTHODE CHEMIN [corps JSON sur stdin]
  local methode="$1" chemin="$2"; shift 2
  curl "${CURL_OPTS[@]}" -X "$methode" "$KC_URL/admin/realms/$REALM$chemin" \
       -H "Authorization: Bearer $JETON_ADMIN" -H 'Content-Type: application/json' "$@"
}

generer_mdp() {
  # 24 caractères base64 (18 octets aléatoires) : largement au-dessus de la politique (12 min.).
  openssl rand -base64 18
}

echo "Realm $REALM sur $KC_URL"
echo "Mots de passe affichés une seule fois : notez-les dans votre gestionnaire de mots de passe."
echo "------------------------------------------------------------------------"

for pseudo in "${ORDRE[@]}"; do
  # Utilisateur : profil minimal fictif (le profil utilisateur Keycloak exige e-mail, prénom, nom).
  id="$(api GET "/users?username=$pseudo&exact=true" | jq -r '.[0].id // empty')"
  if [[ -z "$id" ]]; then
    jq -n --arg u "$pseudo" '{
        username: $u, enabled: true, emailVerified: true,
        email: ($u + "@example.invalid"), firstName: $u, lastName: "Test"
      }' | api POST "/users" --data-binary @- >/dev/null
    id="$(api GET "/users?username=$pseudo&exact=true" | jq -r '.[0].id')"
    etat="créé"
  else
    etat="existant, mot de passe réinitialisé"
  fi

  # Rôles de realm.
  roles_json="$(for r in ${ROLES[$pseudo]}; do api GET "/roles/$r"; done | jq -s '.')"
  printf '%s' "$roles_json" | api POST "/users/$id/role-mappings/realm" --data-binary @- >/dev/null

  # Mot de passe : imposé par l'environnement ou généré.
  var="PME_MDP_${pseudo^^}"
  mdp="${!var:-}"
  source_mdp="lu dans \$$var"
  if [[ -z "$mdp" ]]; then
    mdp="$(generer_mdp)"
    source_mdp="généré"
  fi
  PME_P="$mdp" jq -n '{type: "password", value: env.PME_P, temporary: false}' \
    | api PUT "/users/$id/reset-password" --data-binary @- >/dev/null

  if [[ "$source_mdp" == "généré" ]]; then
    printf '%-10s %-38s rôles: %-18s mot de passe: %s\n' "$pseudo" "($etat)" "${ROLES[$pseudo]}" "$mdp"
  else
    printf '%-10s %-38s rôles: %-18s mot de passe: %s\n' "$pseudo" "($etat)" "${ROLES[$pseudo]}" "($source_mdp)"
  fi
done
echo "------------------------------------------------------------------------"
