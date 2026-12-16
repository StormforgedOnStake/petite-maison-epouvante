# Keycloak : realm `pme` du bac à sable (T11)

Ce dossier rend le realm Keycloak **reproductible** : on le détruit, on le recrée, on obtient
exactement la même configuration. Décision : [ADR-0006](../../docs/adr/0006-keycloak.md).

| Fichier | Rôle |
|---|---|
| `realm-pme.json` | Export du realm, importé au démarrage (`--import-realm`). **Sans utilisateur ni secret.** |
| `creer-comptes-test.sh` | Crée les 6 comptes de test par l'API d'administration ; mots de passe lus dans l'environnement ou générés et affichés une fois. |
| `generer-configmap.sh` | Recopie `realm-pme.json` dans la ConfigMap Kubernetes (`--verifier` : contrôle d'écart). |
| `../k8s/bacs-a-sable/keycloak/` | Deployment, Service, Ingress, ConfigMap pour k3d. |

## 1. Ce que contient le realm (et pourquoi)

| Élément | Valeur | Raison |
|---|---|---|
| Rôles de realm | `membre`, `moderateur`, `admin` | H5. Pas d'héritage : un modérateur reçoit `membre` **et** `moderateur`. |
| Client `troc-web` | confidentiel, Authorization Code + PKCE S256, redirect `https://troc.pme.localhost/login/oauth2/code/keycloak` | Futur front Thymeleaf. Secret **généré par Keycloak** à l'import (lisible dans la console, onglet *Credentials*), jamais versionné. |
| Client `troc-service` | bearer-only, aucun flux | Ne sert que de **nom d'audience** (`aud`) : l'API refuse un jeton qui ne lui est pas destiné. |
| Client `troc-tests` | public, **Direct Access Grants** (login/mot de passe en direct) | Tests automatisés et curl. **Réservé au bac à sable, interdit en cible** (voir § 6). |
| Mapper d'audience | sur `troc-web` et `troc-tests` : ajoute `troc-service` à `aud` du jeton d'accès (pas du jeton d'identité) | Vérifié côté API. |
| Brute force | 5 échecs → blocage temporaire, +60 s par palier, max 15 min | Freine le test de mots de passe en rafale. |
| Politique de mot de passe | `length(12) and maxLength(128) and notUsername and notEmail and passwordHistory(5)` | Référence S3 (12 caractères min.). |
| Durées de vie | jeton d'accès **5 min**, code 60 s, session SSO inactive 30 min / max 10 h, refresh token à usage unique | Limite l'impact d'un jeton volé. |
| `sslRequired` | `external` | HTTPS obligatoire sauf depuis localhost / IP privées (poste local). |
| Events | connexion + administration activés (sans le détail des représentations), conservés 1 an, écrits aussi dans les journaux (`jboss-logging`) | Traçabilité (NIS 2 art. 21, décision S3 n°6 : collecte par Loki en Z4). |
| Inscription, mot de passe oublié | désactivés | Pas de SMTP en V1 ; comptes créés par script. |

Non inclus volontairement : utilisateurs, secrets, OTP obligatoire (voir § 6).

## 2. Démarrage local (docker compose)

```bash
cp infra/local/.env.example infra/local/.env
# Éditer infra/local/.env : remplacer chaque « change-me », par ex. par : openssl rand -base64 24
docker compose -f infra/local/compose.yaml --env-file infra/local/.env up -d keycloak
docker compose -f infra/local/compose.yaml --env-file infra/local/.env ps     # attendre « healthy »
```

- Keycloak écoute sur http://localhost:8180 (console : http://localhost:8180/admin/, compte du `.env`).
- Le realm est importé **au premier démarrage seulement** (stratégie `IGNORE_EXISTING`). Après une
  modification de `realm-pme.json` : `docker compose ... down` puis `up` (la base H2 de `start-dev`
  vit dans le conteneur et disparaît avec lui).

Créer les comptes de test (lit `KEYCLOAK_ADMIN` et `KEYCLOAK_ADMIN_PASSWORD` du `.env`) :

```bash
set -a; . infra/local/.env; set +a
infra/keycloak/creer-comptes-test.sh
```

Les mots de passe s'affichent **une seule fois** : les noter dans un gestionnaire de mots de passe.
Relancer le script réinitialise les mots de passe (et en affiche de nouveaux). Pour imposer un
mot de passe : variable `PME_MDP_<PSEUDO>` (ex. `PME_MDP_LUCIE_M`) dans le `.env`.

| Compte | Rôles |
|---|---|
| `lucie_m`, `marc_b`, `zoe_k` | membre |
| `nadia_mod`, `yann_mod` | membre, moderateur |
| `admin_pme` | admin |

Démarrer troc-service sur le poste (les valeurs par défaut pointent déjà sur ce Keycloak) :

```bash
cd services/troc-service
TROC_BAC_A_SABLE_ACTIF=true ./mvnw spring-boot:run
```

## 3. Obtenir un jeton et lire ses claims

```bash
# Saisie masquée du mot de passe : il n'apparaît ni à l'écran ni dans l'historique.
read -rs -p "Mot de passe de nadia_mod : " MDP; echo
JETON=$(curl -s -X POST http://localhost:8180/realms/pme/protocol/openid-connect/token \
  -d grant_type=password -d client_id=troc-tests -d username=nadia_mod \
  --data-urlencode "password=$MDP" | jq -r .access_token)
unset MDP

# Un JWT = 3 parties base64url séparées par des points : en-tête.claims.signature
cut -d. -f2 <<<"$JETON" | tr '_-' '/+' | base64 -d 2>/dev/null \
  | jq '{iss, aud, azp, exp: (.exp|todate), preferred_username, realm_access}'
```

Résultat (extrait réel) :

```json
{
  "iss": "http://localhost:8180/realms/pme",
  "aud": ["troc-service", "account"],
  "azp": "troc-tests",
  "preferred_username": "nadia_mod",
  "realm_access": { "roles": ["moderateur", "membre", "default-roles-pme", "offline_access", "uma_authorization"] }
}
```

Ce que troc-service vérifie, dans l'ordre : signature RS256 avec les clés publiques du realm
(JWKS), `exp`/`nbf` (tolérance 60 s), `iss` = `troc.securite.emetteur` **à l'identique**,
`aud` contient `troc.securite.audience`. Puis `realm_access.roles` devient `ROLE_membre`,
`ROLE_moderateur`... utilisés par `@PreAuthorize("hasRole('moderateur')")`.

Ne jamais coller un vrai jeton dans un site de décodage en ligne : la commande ci-dessus suffit.

## 4. Bac à sable k3d (`infra/k8s/bacs-a-sable/keycloak/`)

Prérequis fournis par T10 : namespace `pme-app`, cert-manager et `ClusterIssuer pme-ca-issuer`,
middleware Traefik `en-tetes-securite` dans `pme-app`.

```bash
# 1. Secret admin, créé par commande (jamais en fichier). La substitution <(...) évite que le
#    mot de passe apparaisse dans la liste des processus.
kubectl -n pme-app create secret generic keycloak-admin --from-env-file=<(
  printf 'KC_BOOTSTRAP_ADMIN_USERNAME=admin-pme\nKC_BOOTSTRAP_ADMIN_PASSWORD=%s\n' "$(openssl rand -base64 24)")

# 2. Realm (ConfigMap générée depuis realm-pme.json), Deployment, Service, Ingress
infra/keycloak/generer-configmap.sh --verifier     # la ConfigMap versionnée est-elle à jour ?
kubectl apply -k infra/k8s/bacs-a-sable/keycloak
kubectl -n pme-app rollout status deploy/keycloak --timeout=5m

# 3. Comptes de test, par un port-forward (la console et l'API admin ne passent pas par l'Ingress)
kubectl -n pme-app port-forward svc/keycloak 8180:8080 &
export KC_ADMIN=admin-pme
export KC_ADMIN_PASSWORD="$(kubectl -n pme-app get secret keycloak-admin -o jsonpath='{.data.KC_BOOTSTRAP_ADMIN_PASSWORD}' | base64 -d)"
KC_URL=http://localhost:8180 infra/keycloak/creer-comptes-test.sh
unset KC_ADMIN_PASSWORD

# 4. Jeton par l'URL publique (CA locale pme-ca à faire confiance, cf. T10)
curl --cacert pme-ca.crt -s -X POST https://auth.pme.localhost/realms/pme/protocol/openid-connect/token ...
```

Points de conception :

- **Émetteur public, clés internes.** `KC_HOSTNAME=https://auth.pme.localhost` fixe `iss` de
  tous les jetons, même obtenus par le réseau interne. Dans un pod, `auth.pme.localhost` résout
  vers le pod lui-même (`*.localhost` = 127.0.0.1) : troc-service doit donc lire les clés par
  le Service. Variables à poser sur le Deployment troc-service :
  `TROC_SECURITE_EMETTEUR=https://auth.pme.localhost/realms/pme`,
  `TROC_SECURITE_JWK_SET_URI=http://keycloak.pme-app.svc.cluster.local:8080/realms/pme/protocol/openid-connect/certs`.
- **Ingress minimal** : seuls `/realms/pme/` et `/resources/` sont publiés (inspiré des « exposed path
  recommendations » Keycloak, resserré au realm applicatif : le realm `master`, donc la connexion
  d'administration, n'est pas joignable depuis l'Ingress). Console d'administration : `port-forward` puis
  http://localhost:8180/admin/ (`KC_HOSTNAME_ADMIN`). `/health` et `/metrics` restent sur le port
  de management 9000, jamais exposé.
- **Base `dev-file` assumée en bac à sable** : H2 dans un `emptyDir`, une réplique. Au redémarrage
  du pod, le realm est réimporté et les comptes sont à recréer. **Cible** : base `keycloak` dédiée,
  utilisateur distinct, PostgreSQL de Z3 (`KC_DB=postgres`, `KC_DB_URL`, identifiants par Secret),
  2 répliques (le commentaire d'en-tête de `deployment.yaml` donne les variables).
- Conteneur non-root (uid 1000), `allowPrivilegeEscalation: false`, capacités supprimées,
  seccomp `RuntimeDefault`, pas de jeton de ServiceAccount monté. Système de fichiers en écriture
  (mode `start` reconstruit Quarkus) : la cible utilisera une image optimisée (`kc.sh build`).

## 5. Résultats obtenus le 2026-12-16

Environnement : Docker 29.9.3, image `keycloak/keycloak:26.8.3`, troc-service 0.1.0-SNAPSHOT
(jar, Java 21) sur le même poste. Les mots de passe, générés par le script, ne sont reproduits
nulle part ; les jetons sont dans des variables shell.

**a) Keycloak + import du realm**

```text
$ docker run -d --name t11-keycloak -p 127.0.0.1:8180:8080 -p 127.0.0.1:9100:9000 \
    -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=<généré> -e KC_HEALTH_ENABLED=true \
    -v $PWD/infra/keycloak/realm-pme.json:/opt/keycloak/data/import/realm-pme.json:ro \
    keycloak/keycloak:26.8.3 start-dev --import-realm
Full importing from file /opt/keycloak/bin/../data/import/realm-pme.json
Realm 'pme' imported
KC-SERVICES0032: Import finished successfully
$ curl -s http://127.0.0.1:9100/health/ready     -> {"status": "UP", ...}
```

Contrôles par l'API admin : secret `troc-web` généré (présent), PKCE `S256`, `passwordPolicy`,
`bruteForceProtected: true`, `eventsEnabled: true`, `adminEventsEnabled: true`,
`accessTokenLifespan: 300`, `sslRequired: external`.

**b) Comptes de test**

```text
$ KC_ADMIN=admin KC_ADMIN_PASSWORD=<généré> infra/keycloak/creer-comptes-test.sh
lucie_m    (créé)   rôles: membre             mot de passe: <affiché une fois, masqué ici>
marc_b     (créé)   rôles: membre             ...
zoe_k      (créé)   rôles: membre             ...
nadia_mod  (créé)   rôles: membre moderateur  ...
yann_mod   (créé)   rôles: membre moderateur  ...
admin_pme  (créé)   rôles: admin              ...
```

Relance : `(existant, mot de passe réinitialisé)`, code retour 0 (script rejouable).

**c) troc-service pointé sur ce Keycloak**

```text
$ TROC_SECURITE_EMETTEUR=http://localhost:8180/realms/pme TROC_BAC_A_SABLE_ACTIF=true \
    java -jar target/troc-service-0.1.0-SNAPSHOT.jar
Started TrocServiceApplication in 2.346 seconds
```

**d) Appels** (`API=http://localhost:8080/api/v1/bac-a-sable`, `$NADIA`, `$LUCIE`, `$ADMIN` =
jetons obtenus par le client `troc-tests` comme au § 3)

| Commande | Résultat |
|---|---|
| `curl -i $API/moi` (sans jeton) | **401** `application/problem+json`, `WWW-Authenticate: Bearer ...`, `{"type":".../erreurs/non-authentifie","title":"Authentification requise","status":401,...}` |
| `curl -H "Authorization: Bearer $NADIA" $API/moi` | **200** `{"pseudonyme":"nadia_mod","roles":["default-roles-pme","membre","moderateur","offline_access","uma_authorization"]}` |
| `curl -H "Authorization: Bearer $LUCIE" $API/moi` | **200** `{"pseudonyme":"lucie_m","roles":["default-roles-pme","membre","offline_access","uma_authorization"]}` |
| `curl -H "Authorization: Bearer $LUCIE" $API/moderation` | **403** `application/problem+json`, `{"type":".../erreurs/acces-refuse","title":"Accès refusé","status":403,...}` |
| `curl -H "Authorization: Bearer $NADIA" $API/moderation` | **200** `{"statut":"ok"}` |
| `curl -H "Authorization: Bearer $ADMIN" $API/moi` (admin_pme, sans `membre`) | **403** problem+json |
| jeton de nadia_mod à signature altérée | **401**, `error="invalid_token"`, « Invalid signature » |
| jeton du realm `master` (autre émetteur, autres clés) | **401**, « no matching key(s) found » |
| jeton de nadia_mod rejoué à 13:36:45 (expiré à 13:35:34, + 60 s de tolérance) | **401**, « Jwt expired at 2026-12-16T13:35:34Z » |
| `curl http://localhost:8080/actuator/health/readiness` | **200** `{"status":"UP"}` |
| `curl http://localhost:8080/api/v1/ping` (sans jeton) | **200** (sonde de fumée publique, voir § 7) |

**e) Sécurité du realm, constatée**

- Brute force : 6 mauvais mots de passe sur `marc_b`, puis le **bon** mot de passe est refusé
  (`invalid_grant`) : compte bloqué temporairement, sans le révéler à l'attaquant.
- Politique : `reset-password` à `court` → 400 « longueur minimale de 12 ».
- Events : `LOGIN_ERROR` visibles dans l'API `events` et dans les journaux ; events admin
  `CREATE REALM_ROLE_MAPPING`, `ACTION USER` enregistrés.

**f) Configuration du Deployment k3d rejouée en conteneur** (mêmes variables que
`deployment.yaml`, mode `start`, `--user 1000:0 --cap-drop ALL --security-opt no-new-privileges`,
H2 en tmpfs) : `Keycloak 26.8.3 ... started`, `Realm 'pme' imported`, `/health/ready` UP en
moins de 20 s. Jeton obtenu avec en-têtes `X-Forwarded-*` : `iss = https://auth.pme.localhost/realms/pme`
(émetteur public fixe). Une seconde instance troc-service configurée avec cet émetteur et
`TROC_SECURITE_JWK_SET_URI=http://localhost:8181/realms/pme/protocol/openid-connect/certs`
(clés lues par l'URL interne) répond **200** à nadia_mod sur `$API/moderation` : le découpage
émetteur public / JWKS interne fonctionne. Le cluster k3d lui-même n'a pas été déployé dans
cette tâche (fourni par T10).

**g) compose** : `docker compose -f infra/local/compose.yaml up -d keycloak` → conteneur
`healthy` (sonde sur le port 9000), script de comptes exécuté deux fois avec succès.

Tous les conteneurs et processus de la preuve ont été arrêtés et supprimés.

## 6. Limites et écarts avec la cible

- **Direct Access Grants (`troc-tests`)** : le mot de passe de l'utilisateur transite par le
  client, sans MFA possible ; flux déconseillé par OAuth 2.1. Toléré **uniquement** dans le realm
  de bac à sable pour automatiser les tests. **En cible : supprimer le client `troc-tests`.**
- **OTP** : en cible, OTP obligatoire pour `moderateur` et `admin` (flux navigateur avec
  condition « rôle de l'utilisateur »). Non activé en bac à sable (incompatible avec les tests
  par mot de passe) ; à configurer avant la mise en production.
- **Compte admin bootstrap** : temporaire (Keycloak l'indique dans la console). En cible, créer
  un administrateur nominatif avec OTP et supprimer/désactiver le compte bootstrap.
- **Realm `master` et brute force** : non exposé par l'Ingress, mais atteignable depuis le cluster
  (Service, port-forward) ; la protection anti brute force n'y est pas activée en bac à sable.
  En cible : l'activer sur `master`, restreindre l'accès au Service par NetworkPolicy.
- **En-têtes de proxy** : `KC_PROXY_TRUSTED_ADDRESSES=10.42.0.0/16` (pods k3s) est une plage large ;
  en cible, limiter aux adresses de Traefik.
- **`KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true`** : prévu pour l'échange de code depuis le pod (T22) ;
  à retester à ce moment-là.
- **Rôles techniques** dans le jeton (`default-roles-pme`, `offline_access`, `uma_authorization`) :
  sans effet sur l'API (aucune règle ne les utilise).
- **Claims de profil** (`email`, `name`) présents dans le jeton d'accès par les scopes par défaut ;
  les comptes de test ont des adresses fictives `@example.invalid`. Minimisation à revoir en cible.
- **Events** : conservés 1 an dans la base Keycloak et émis dans les journaux ; la rétention
  réelle dépend de Loki (Z4, hors T11).

## 7. Côté troc-service (paquet `fr.pme.troc.securite`)

| Chemin | Accès |
|---|---|
| `/actuator/health/**`, `/actuator/info` | public (sondes Kubernetes) |
| `GET /api/v1/ping` | **public** : sonde de fumée du sprint 0, sans donnée, appelée sans jeton par les tests de déploiement ; seule exception explicite sous `/api/**` |
| `/api/**` (tout le reste) | jeton valide obligatoire ; rôle fin par `@PreAuthorize` ; sans session ; CSRF désactivé **pour `/api/**` seulement** |
| `/api/v1/bac-a-sable/moi` (membre), `/api/v1/bac-a-sable/moderation` (moderateur) | **routes de bac à sable hors contrat, à retirer en T17** ; désactivées sauf `TROC_BAC_A_SABLE_ACTIF=true` |
| tout autre chemin | 401 (réservé au futur front, CSRF actif) |

Variables : `TROC_SECURITE_EMETTEUR` (défaut `http://localhost:8180/realms/pme`),
`TROC_SECURITE_AUDIENCE` (défaut `troc-service`), `TROC_SECURITE_JWK_SET_URI` (défaut : déduite de
l'émetteur), `TROC_BAC_A_SABLE_ACTIF` (défaut `false`). Le service démarre sans Keycloak : les clés
sont chargées à la première requête authentifiée. Tests : `SecuriteApiTest` (règles d'accès),
`ValidationJetonTest` (vrais jetons RSA signés dans le test : émetteur, audience, expiration,
signature, algorithme HS256 refusés).
