#!/usr/bin/env bash
# Tests automatiques du bac à sable 1 (T10). Code de sortie 0 si tout est conforme.
#   ./scripts/verifier.sh
# Indicateur qualité alimenté : « exigences de sécurité de la bordure vérifiées automatiquement »
# (HTTPS forcé, TLS >= 1.2, HSTS, CA attendue, cloisonnement réseau entre zones).
set -euo pipefail

# shellcheck source=SCRIPTDIR/commun.sh
source "$(dirname "${BASH_SOURCE[0]}")/commun.sh"

# Image de la sonde réseau : étiquette + empreinte épinglées.
IMAGE_SONDE="${PME_IMAGE_SONDE:-busybox:1.37.0@sha256:5b0da975d434fb4475a57a353c505122dffbe8b066b7414a3a4391e20bc41028}"
CIBLE_INTERNE="http://demo-whoami.pme-app.svc.cluster.local:8080/"

exiger_commande kubectl "Installer kubectl v1.37."
exiger_commande curl    "Installer curl."
exiger_commande openssl "Installer OpenSSL."
verifier_contexte_local
[[ -f "${CA_FICHIER}" ]] || stop "Certificat CA introuvable (${CA_FICHIER}) : lancer d'abord ./scripts/demarrer.sh"

RESOLUTION_HTTP=(--resolve "${HOTE_DEMO}:${PME_HTTP_PORT}:127.0.0.1")
RESOLUTION_HTTPS=(--resolve "${HOTE_DEMO}:${PME_HTTPS_PORT}:127.0.0.1")
URL_HTTP="http://${HOTE_DEMO}:${PME_HTTP_PORT}/"
URL_HTTPS="https://${HOTE_DEMO}:${PME_HTTPS_PORT}/"

reussis=0
rates=0
reussi() { ok "$*"; reussis=$((reussis + 1)); }
rate()   { echec "$*"; rates=$((rates + 1)); }

poignee_tls() { # poignee_tls <option openssl> : affiche le compte rendu d'une poignée de main TLS
  openssl s_client -connect "127.0.0.1:${PME_HTTPS_PORT}" -servername "${HOTE_DEMO}" \
    -CAfile "${CA_FICHIER}" "$@" </dev/null 2>&1 || true
}

# --- Test 1 : HTTP redirigé vers HTTPS ------------------------------------------------------
info "Test 1 : HTTP -> HTTPS"
reponse="$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "${RESOLUTION_HTTP[@]}" "${URL_HTTP}" || true)"
code="${reponse%% *}"
cible="${reponse#* }"
if [[ "${code}" == "301" || "${code}" == "308" ]] && [[ "${cible}" == https://${HOTE_DEMO}* ]]; then
  reussi "HTTP renvoie ${code} vers ${cible}"
else
  rate "HTTP renvoie « ${reponse} » (attendu : 301 ou 308 vers https://${HOTE_DEMO}/)"
fi

# --- Test 2 : certificat émis par pme-ca et chaîne valide ------------------------------------
info "Test 2 : certificat servi pour ${HOTE_DEMO}"
compte_rendu="$(poignee_tls)"
emetteur="$(printf '%s\n' "${compte_rendu}" | openssl x509 -noout -issuer 2>/dev/null || true)"
if [[ "${emetteur}" == *"CN = pme-ca"* || "${emetteur}" == *"CN=pme-ca"* ]] \
   && grep -q 'Verify return code: 0 (ok)' <<<"${compte_rendu}"; then
  reussi "Certificat émis par pme-ca, chaîne vérifiée avec ${CA_FICHIER}"
else
  rate "Certificat inattendu (${emetteur:-aucun}) ou chaîne non vérifiée"
fi

# --- Test 3 : TLS 1.1 refusé, TLS 1.2 accepté ------------------------------------------------
info "Test 3 : versions TLS"
# SECLEVEL=0 : on autorise le CLIENT à proposer TLS 1.1, pour que le refus vienne bien du serveur.
tls11="$(poignee_tls -tls1_1 -cipher 'DEFAULT:@SECLEVEL=0')"
if grep -q 'alert protocol version' <<<"${tls11}"; then
  reussi "TLS 1.1 refusé par le serveur (alerte « protocol version »)"
elif grep -qiE 'no protocols available|unknown option|wrong version number' <<<"${tls11}"; then
  alerte "TLS 1.1 non testable : l'OpenSSL local refuse lui-même TLS 1.1 (résultat non probant)"
elif grep -q 'Cipher is (NONE)' <<<"${tls11}"; then
  reussi "TLS 1.1 : aucune session établie"
else
  rate "TLS 1.1 semble accepté !"
fi
tls12="$(poignee_tls -tls1_2)"
if grep -q 'Protocol *: TLSv1.2' <<<"${tls12}" && grep -q 'Verify return code: 0 (ok)' <<<"${tls12}"; then
  reussi "TLS 1.2 accepté"
else
  rate "TLS 1.2 refusé ou chaîne invalide"
fi

# --- Test 4 : réponse 200 et en-têtes de sécurité --------------------------------------------
info "Test 4 : réponse de la démo et en-têtes de sécurité"
entetes="$(curl -s -D - -o /dev/null --cacert "${CA_FICHIER}" "${RESOLUTION_HTTPS[@]}" "${URL_HTTPS}" || true)"
if grep -qE '^HTTP/[0-9.]+ 200' <<<"${entetes}"; then
  reussi "La démo répond 200 en HTTPS (certificat vérifié)"
else
  rate "La démo ne répond pas 200 : $(head -n 1 <<<"${entetes}")"
fi
if grep -qi '^strict-transport-security: max-age=31536000; includeSubDomains' <<<"${entetes}"; then
  reussi "HSTS présent (1 an, includeSubDomains)"
else
  rate "En-tête HSTS absent ou incorrect"
fi
for e in 'x-content-type-options: nosniff' 'x-frame-options: DENY' 'referrer-policy: strict-origin-when-cross-origin'; do
  if grep -qi "^${e}" <<<"${entetes}"; then reussi "En-tête « ${e} »"; else rate "En-tête « ${e} » absent"; fi
done

# --- Test 5 : cloisonnement réseau ----------------------------------------------------------
# Une sonde (busybox, non-root, conforme « restricted ») tente de joindre la démo directement,
# sans passer par Traefik. Attendu : DNS OK (autorisé) mais connexion BLOQUÉE.
# La sonde est un pod qui reste en vie : kube-router installe les règles réseau d'un pod quelques
# instants APRÈS son démarrage. On attend donc qu'elle soit prête, puis la synchronisation, avant
# de tester par « kubectl exec » (constaté le 2026-12-16 : un pod éphémère passe pendant ce délai).
sonde() { # sonde <namespace> : affiche la sortie de la sonde
  local ns="$1" nom
  nom="sonde-reseau-$(date +%s)"
  kc apply -f - >/dev/null <<YAML
apiVersion: v1
kind: Pod
metadata:
  name: ${nom}
  namespace: ${ns}
  labels:
    app.kubernetes.io/part-of: verification-t10
spec:
  restartPolicy: Never
  automountServiceAccountToken: false
  terminationGracePeriodSeconds: 1
  securityContext:
    runAsNonRoot: true
    runAsUser: 65534
    runAsGroup: 65534
    seccompProfile:
      type: RuntimeDefault
  containers:
    - name: sonde
      image: ${IMAGE_SONDE}
      command: ["sleep", "300"]
      securityContext:
        allowPrivilegeEscalation: false
        readOnlyRootFilesystem: true
        capabilities:
          drop: ["ALL"]
      resources:
        requests: {cpu: 10m, memory: 8Mi}
        limits: {cpu: 100m, memory: 32Mi}
YAML
  kc -n "${ns}" wait --for=condition=Ready "pod/${nom}" --timeout=90s >/dev/null 2>&1 || true
  sleep 10 # synchronisation des règles par kube-router
  kc -n "${ns}" exec "${nom}" -- sh -c "
    if nslookup demo-whoami.pme-app.svc.cluster.local >/dev/null 2>&1; then echo DNS_OK; else echo DNS_KO; fi
    if wget -q -T 5 -O /dev/null ${CIBLE_INTERNE} 2>/dev/null; then echo JOINT; else echo BLOQUE; fi
  " 2>/dev/null || true
  kc -n "${ns}" delete pod "${nom}" --wait=false >/dev/null 2>&1 || true
}

info "Test 5a : NetworkPolicy, un pod de pme-donnees (Z3) ne joint pas pme-app (Z2)"
sortie="$(sonde pme-donnees)"
if grep -q BLOQUE <<<"${sortie}" && grep -q DNS_OK <<<"${sortie}"; then
  reussi "pme-donnees -> pme-app:8080 bloqué (DNS autorisé)"
else
  rate "pme-donnees -> pme-app : résultat « $(tr '\n' ' ' <<<"${sortie}") » (attendu : DNS_OK BLOQUE)"
fi

info "Test 5b : NetworkPolicy, un pod hors zones (namespace default) ne joint pas pme-app"
sortie="$(sonde default)"
if grep -q BLOQUE <<<"${sortie}" && grep -q DNS_OK <<<"${sortie}"; then
  reussi "default -> pme-app:8080 bloqué (seul Traefik entre en Z2)"
else
  rate "default -> pme-app : résultat « $(tr '\n' ' ' <<<"${sortie}") » (attendu : DNS_OK BLOQUE)"
fi

# --- Test 6 : Pod Security Admission « restricted » ------------------------------------------
info "Test 6 : un pod root / sans durcissement est refusé dans pme-app"
refus="$(kc -n pme-app run test-psa --image="${IMAGE_SONDE}" --restart=Never --dry-run=server -- true 2>&1 || true)"
if grep -q 'violates PodSecurity "restricted' <<<"${refus}"; then
  reussi "Pod non durci refusé par Pod Security Admission (restricted)"
else
  rate "Pod non durci accepté dans pme-app : ${refus}"
fi

# --- Bilan ----------------------------------------------------------------------------------
echo
if ((rates == 0)); then
  ok "Bilan : ${reussis} contrôles réussis, 0 échec"
else
  echec "Bilan : ${reussis} contrôles réussis, ${rates} échec(s)"
  exit 1
fi
