# Bac à sable 1 (T10) : k3d + Traefik + cert-manager, TLS de bout en bout

> Tâche T10 (issue #16), sprint 3. Bac à sable **jetable** : il sert à prouver des choix
> techniques avant d'écrire les manifestes de production (T24). Rien ici n'est déployé en cible.

## 1. Objectif

Montrer, sur un poste de développement et en **une commande**, que la future plateforme peut :

1. recevoir le trafic par une **bordure Traefik** (zone Z1) qui force HTTPS (HTTP → 301 vers HTTPS) ;
2. servir un **certificat émis par cert-manager** à partir d'une CA locale `pme-ca` ;
3. refuser **TLS 1.0 / 1.1** et accepter TLS 1.2+, ajouter **HSTS** et les en-têtes de sécurité ;
4. **cloisonner les zones** (namespaces) par des NetworkPolicies « tout interdit sauf… » ;
5. n'accepter que des **pods durcis** (Pod Security Admission `restricted`).

Pourquoi Traefik et pas Ingress NGINX : le contrôleur communautaire Ingress NGINX est retiré depuis
mars 2026 (plus de correctifs de sécurité). Traefik est déjà intégré à k3s : rien à installer
(décision ADR-0010, statut Proposé).

## 2. Ce que contient ce dossier

| Chemin | Rôle |
|---|---|
| `k3d/cluster.yaml` | Cluster k3d `pme-t10` : k3s `v1.37.3-k3s1` épinglé, 1 serveur + 1 agent, ports 80/443 paramétrables, Traefik intégré conservé |
| `k3d/traefik-config.yaml` | `HelmChartConfig` k3s : redirection 80 → 443 permanente, tableau de bord désactivé et port interne non publié, TLSOption « default » réservée à `kube-system`, journal d'accès JSON, pas d'appel sortant vers traefik.io |
| `socle/00-namespaces.yaml` | Zones : `pme-app` (Z2), `pme-donnees` (Z3), `pme-outillage` (Z4), label `pme.fr/zone`, Pod Security Admission `restricted` (enforce + audit + warn) |
| `socle/10-networkpolicies.yaml` | Dans chaque zone : refus par défaut (entrée et sortie) + DNS autorisé ; `pme-app` : entrée depuis Traefik sur 8080 uniquement |
| `tls/10-…`, `20-…`, `30-…` | Chaîne cert-manager : `ClusterIssuer pme-selfsigned` → `Certificate pme-ca` (CA, ECDSA P-256, 90 jours) → `ClusterIssuer pme-ca-issuer` |
| `tls/40-traefik-tlsoption.yaml` | TLS 1.2 minimum, suites ECDHE + AEAD uniquement, SNI strict |
| `tls/50-traefik-middleware-en-tetes.yaml` | En-têtes : HSTS 1 an `includeSubDomains`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin` |
| `tls/cible/letsencrypt-prod.exemple.yaml` | **Cible**, non appliqué en local : `ClusterIssuer letsencrypt-prod` (ACME HTTP-01 via Traefik) |
| `demo/` | Démo `traefik/whoami` v1.11.0 (épinglée par empreinte), non-root, système de fichiers en lecture seule, capacités retirées, seccomp, requests/limits ; Service ; Ingress `troc.pme.localhost` |
| `keycloak/` | Bac à sable 2 (T11) : Keycloak 26.8.3, realm `pme`, Ingress `auth.pme.localhost`, NetworkPolicies du flux F05 (voir [infra/keycloak/README.md](../../keycloak/README.md)) |
| `rabbitmq/` | Bac à sable 3 (T12) : RabbitMQ 4.4.2 dans `pme-donnees`, topologie `annonces`, NetworkPolicies Z2 → Z3 sur 5672 (voir [rabbitmq/README.md](rabbitmq/README.md)) |
| `scripts/demarrer.sh` | Crée tout (≈ 3 à 5 min la première fois) |
| `scripts/verifier.sh` | 12 contrôles automatiques ; code retour 0 si tout est conforme |
| `scripts/arreter.sh` | Supprime le cluster et le certificat exporté |

Schéma du flux testé :

```
navigateur / curl ──HTTP :80──► Traefik (kube-system, Z1) ──301──► HTTPS
navigateur / curl ──HTTPS :443 (TLS 1.2+, cert. pme-ca)──► Traefik ──HTTP :8080──► demo-whoami (pme-app, Z2)
pod de pme-donnees (Z3) ──X──► demo-whoami        (bloqué par les NetworkPolicies)
```

## 3. Prérequis

| Outil | Version testée | Installation |
|---|---|---|
| Docker (Engine ou Desktop) | 27+ | <https://docs.docker.com/get-docker/> |
| k3d | v5.9.0 | <https://k3d.io/stable/#installation> |
| kubectl | v1.37.x | <https://kubernetes.io/docs/tasks/tools/> |
| openssl, curl | toute version récente | paquets du système |

Il faut aussi : un accès Internet (Docker Hub, ghcr.io, quay.io, github.com), environ 2 Go de
mémoire libre, et les ports **80 et 443 libres** sur la machine (sinon voir §4.2).
Aucun compte, aucun mot de passe, aucun secret à fournir : tout est généré dans le cluster.

Contrôle rapide :

```bash
docker info >/dev/null && echo "Docker OK"
k3d version        # doit afficher v5.9.x
kubectl version --client
```

## 4. Mode d'emploi pas à pas

Toutes les commandes se lancent **depuis ce dossier** :

```bash
cd infra/k8s/bacs-a-sable
```

### 4.1 Démarrer

```bash
./scripts/demarrer.sh
```

Le script affiche 8 étapes : prérequis, création du cluster, configuration de Traefik, socle,
installation de cert-manager v1.21.3 (manifeste officiel), chaîne TLS, démo, export de la CA.
Il se termine par l'adresse de la démo et un rappel sur la CA. Il est **relançable** : si le
cluster existe déjà, il est réutilisé et les manifestes sont réappliqués.

Toutes les commandes `kubectl` du script visent explicitement le contexte `k3d-pme-t10`, et le
script s'arrête si ce contexte ne pointe pas vers une adresse locale : aucun risque de modifier
un autre cluster.

### 4.2 Si les ports 80 ou 443 sont déjà pris

Le script le détecte et s'arrête. Relancer avec d'autres ports :

```bash
PME_HTTP_PORT=8080 PME_HTTPS_PORT=8443 ./scripts/demarrer.sh
PME_HTTP_PORT=8080 PME_HTTPS_PORT=8443 ./scripts/verifier.sh
```

La démo est alors sur `https://troc.pme.localhost:8443/`. Limite : la redirection HTTP → HTTPS de
Traefik vise toujours le port 443 (`Location: https://troc.pme.localhost/`) ; le contrôle
automatique ne vérifie que le code 301/308 et le schéma `https`.

### 4.3 Vérifier

```bash
./scripts/verifier.sh
```

Résultat attendu (12 lignes `[OK]`, puis le bilan) :

```
==> Test 1 : HTTP -> HTTPS
[OK] HTTP renvoie 301 vers https://troc.pme.localhost/
==> Test 2 : certificat servi pour troc.pme.localhost
[OK] Certificat émis par pme-ca, chaîne vérifiée avec .../pme-ca.crt
==> Test 3 : versions TLS
[OK] TLS 1.1 refusé par le serveur (alerte « protocol version »)
[OK] TLS 1.2 accepté
==> Test 4 : réponse de la démo et en-têtes de sécurité
[OK] La démo répond 200 en HTTPS (certificat vérifié)
[OK] HSTS présent (1 an, includeSubDomains)
[OK] En-tête « x-content-type-options: nosniff »
[OK] En-tête « x-frame-options: DENY »
[OK] En-tête « referrer-policy: strict-origin-when-cross-origin »
==> Test 5a : NetworkPolicy, un pod de pme-donnees (Z3) ne joint pas pme-app (Z2)
[OK] pme-donnees -> pme-app:8080 bloqué (DNS autorisé)
==> Test 5b : NetworkPolicy, un pod hors zones (namespace default) ne joint pas pme-app
[OK] default -> pme-app:8080 bloqué (seul Traefik entre en Z2)
==> Test 6 : un pod root / sans durcissement est refusé dans pme-app
[OK] Pod non durci refusé par Pod Security Admission (restricted)

[OK] Bilan : 12 contrôles réussis, 0 échec
```

Ce que fait chaque test, pour pouvoir l'expliquer :

| Test | Commande sous-jacente | Ce qui prouve le résultat |
|---|---|---|
| 1 | `curl http://troc.pme.localhost/` | code 301 ou 308 et `Location` en `https://` |
| 2 | `openssl s_client -servername troc.pme.localhost -CAfile pme-ca.crt` | émetteur `CN = pme-ca` et `Verify return code: 0 (ok)` |
| 3 | `openssl s_client -tls1_1` puis `-tls1_2` | alerte serveur `protocol version` (le client est volontairement autorisé à proposer TLS 1.1, pour que le refus vienne bien du serveur) |
| 4 | `curl --cacert pme-ca.crt -D -` | statut 200 et en-têtes présents |
| 5a / 5b | pod busybox non-root dans `pme-donnees` puis `default`, `wget` direct vers `demo-whoami.pme-app:8080` | `DNS_OK` (le DNS reste autorisé) et `BLOQUE` |
| 6 | `kubectl run --dry-run=server` d'un pod non durci dans `pme-app` | refus `violates PodSecurity "restricted…"` |

Indicateur qualité alimenté : « exigences de sécurité de la bordure vérifiées automatiquement »
(nombre de contrôles réussis / total). Le script peut être repris tel quel dans un job CI k3d.

### 4.4 Voir la démo dans un navigateur

Ouvrir <https://troc.pme.localhost/>. Les noms en `.localhost` pointent vers la machine locale
sans rien configurer (Firefox, Chrome, curl récent). Sans étape supplémentaire, le navigateur
affiche un avertissement : il ne connaît pas `pme-ca`.

**Faire confiance à la CA locale (facultatif)** : importer `./pme-ca.crt` comme autorité de
certification (les commandes par système sont affichées à la fin de `demarrer.sh`). Précautions :

- cette CA peut signer n'importe quel nom : ne l'importer que le temps du bac à sable et la
  **retirer** ensuite ; sa clé privée ne quitte jamais le cluster et disparaît avec lui ;
- chaque `demarrer.sh` sur un cluster neuf crée une **nouvelle** CA : réimporter si besoin.

### 4.5 Explorer à la main (facultatif)

```bash
kubectl --context k3d-pme-t10 get namespaces --show-labels
kubectl --context k3d-pme-t10 get networkpolicies -A
kubectl --context k3d-pme-t10 get clusterissuers,certificates -A
kubectl --context k3d-pme-t10 -n pme-app describe ingress demo-whoami
kubectl --context k3d-pme-t10 -n kube-system logs deploy/traefik --tail=5   # journal d'accès JSON
```

### 4.6 Arrêter

```bash
./scripts/arreter.sh
```

Supprime le cluster (et donc la CA et sa clé) ainsi que `./pme-ca.crt`, puis rappelle de retirer
la CA du navigateur si elle y a été importée.

## 5. Dépannage

| Symptôme | Cause probable | Solution |
|---|---|---|
| `Le port 80 est déjà utilisé` | un autre serveur web local | §4.2 |
| `Docker ne répond pas` | Docker Desktop non démarré | le démarrer, relancer |
| cluster bloqué au démarrage, log kubelet « cgroup v1 » | hôte ancien en cgroup v1 | géré automatiquement par `demarrer.sh` (option `fail-cgroupv1=false`, avertissement affiché) ; mettre à jour l'hôte à terme |
| pods en `ImagePullBackOff` | pas d'accès à Docker Hub / quay.io / ghcr.io | vérifier le réseau ou le proxy |
| `demarrer.sh` bloqué à l'étape 6 | webhook cert-manager pas encore prêt | le script réessaie 30 fois ; sinon `kubectl --context k3d-pme-t10 -n cert-manager logs deploy/cert-manager-webhook` |
| Test 3 en `[ATTENTION] non testable` | OpenSSL local compilé sans TLS 1.1 | résultat non probant, tester depuis une autre machine (`testssl.sh`, `nmap --script ssl-enum-ciphers`) |

## 6. Limites (à connaître avant la soutenance)

- **Local seulement** : la CA `pme-ca` n'est reconnue par aucun navigateur ; la cible utilisera
  `letsencrypt-prod` (fichier `tls/cible/`), non testable ici car Let's Encrypt doit joindre le
  cluster depuis Internet.
- **Un seul Traefik**, sans haute disponibilité ; en cible la bordure aura son propre namespace
  `pme-bordure` et plusieurs réplicas.
- Flux ouverts en S3 : Z2 → Z3 RabbitMQ 5672 (`rabbitmq/networkpolicies.yaml`) et Z2 → Keycloak 8080
  dans `pme-app` (`keycloak/networkpolicies.yaml`). PostgreSQL 5432 et Z4 → Z2 (métriques, port 8081)
  viendront avec les composants (T17, T23, T24). Le namespace `cert-manager` n'a pas
  de NetworkPolicy dans ce bac à sable.
- **Fenêtre au démarrage d'un pod** : kube-router (contrôleur NetworkPolicy de k3s) installe les
  règles d'un nouveau pod quelques instants après son démarrage. Constaté le 2026-12-16 : un pod
  éphémère de `pme-donnees` a joint Traefik et metrics-server avant d'être filtré. Le même pod,
  testé 10 s plus tard, est bien bloqué. À traiter en cible (CNI appliquant les politiques avant
  le démarrage du conteneur, par ex. Cilium ou Calico, à vérifier dans l'offre du fournisseur).
- Les manifestes d'une **release** cert-manager référencent les images par étiquette
  (`quay.io/jetstack/...:v1.21.3`) et non par empreinte : acceptable en bac à sable ; en cible,
  installer par chart Helm avec empreintes (T24).
- Le contrôle TLS 1.1 dépend de l'OpenSSL du poste (voir dépannage).
- La redirection HTTP → HTTPS ignore un port HTTPS personnalisé (§4.2).

## 7. Résultats obtenus le 2026-12-16

Exécuté par l'agent DevOps dans un environnement Linux de CI (Docker, k3d, kubectl v1.37.4),
**pas** sur le poste du Lead Dev. Cet environnement a un réseau filtré (Docker Hub joignable,
quay.io et ghcr.io non) et un noyau particulier. Plusieurs contournements ont donc été
nécessaires ; ils sont **hors dépôt** et n'apparaissent dans aucun fichier livré, sauf la
détection cgroup v1 qui est utile à tous.

### Ce qui a réellement tourné

| Élément | Résultat |
|---|---|
| Cluster `pme-t10` créé depuis `k3d/cluster.yaml` (k3s v1.37.3+k3s1, 1 serveur + 1 agent) | **OK**, 2 nœuds `Ready` |
| Traefik intégré à k3s (chart 42.4.1, Traefik 3.7.19) reconfiguré par `k3d/traefik-config.yaml` | **OK** : arguments rendus vérifiés (`redirections.entryPoint.to=:443`, `permanent=true`, `api.dashboard=false`, `defaultTLSResourcesNamespace=kube-system`, `checkNewVersion=false`, `accesslog.format=json`) |
| `socle/` (namespaces, PSA, NetworkPolicies) | **OK** |
| `tls/40` TLSOption et `tls/50` Middleware, `demo/` | **OK**, pod `demo-whoami` prêt (sondes de vie OK malgré le refus par défaut) |
| CRD cert-manager v1.21.3 (module Go `github.com/cert-manager/cert-manager@v1.21.3`, `deploy/crds/`) | **OK**, installées |
| `kubectl apply --dry-run=server` de `tls/10`, `20`, `30` et `tls/cible/letsencrypt-prod.exemple.yaml` | **OK** (4 objets acceptés). Contrôle négatif : un algorithme `DSA` est bien rejeté par le schéma |
| `scripts/verifier.sh` | **12/12 OK** (avec la CA de contournement ci-dessous) |
| Contrôle négatif NetworkPolicy : politiques de `pme-app` retirées | test 5b passe en **ÉCHEC** (`DNS_OK JOINT`) comme attendu, 5a reste bloqué par la sortie de `pme-donnees` : les tests ne sont pas « toujours verts » |
| Contrôle négatif PSA : pod busybox sans `securityContext` dans `pme-app` | **refusé** (`violates PodSecurity "restricted:v1.37"`) |
| `scripts/demarrer.sh` (cluster existant) | étapes 1 à 4 **OK** ; étape 5 : le manifeste officiel `cert-manager.yaml` v1.21.3 a été téléchargé et appliqué, mais les pods restent en `ImagePullBackOff` (quay.io bloqué), arrêt sur délai dépassé |
| Ports paramétrables | `PME_HTTP_PORT=8080 PME_HTTPS_PORT=8443` → k3d lit bien `127.0.0.1:8080:80` ; détection de port occupé testée (80 et 443 occupés, 8443 libre) |
| `shellcheck` 0.11.0 (`-x`, niveau par défaut, et `-o all` hors SC2310/SC2312) | **0 remarque** sur les 4 scripts |
| `scripts/arreter.sh` | **OK**, cluster supprimé |

### Ce qui n'a pas pu tourner ici, et pourquoi

- **cert-manager en fonctionnement** (émission réelle de `pme-ca` et du certificat de l'Ingress) :
  images sur quay.io, bloqué dans cet environnement. **Contournement de preuve** : une CA openssl
  locale reproduisant `pme-ca` (même CN, ECDSA P-256, `CA:TRUE`) a signé un certificat
  `troc.pme.localhost` (ECDSA P-256, SAN, `serverAuth`), chargé à la main dans le Secret
  `pme-app/troc-pme-localhost-tls` (le nom que cert-manager aurait utilisé). Tout ce qui est en
  aval (Traefik, TLSOption, en-têtes, chaîne vérifiée par curl/openssl) a donc été testé en réel ;
  seule l'émission par cert-manager reste **à confirmer chez le Lead Dev**.
- **Empreintes d'images** : faute d'accès direct des nœuds au registre, les images ont été
  importées par `docker save | ctr import`, ce qui ne conserve pas l'empreinte du registre. La démo
  et la sonde ont donc tourné avec l'étiquette seule (`traefik/whoami:v1.11.0`, `busybox:1.37.0`) ;
  les fichiers livrés gardent étiquette + empreinte, à confirmer chez le Lead Dev.

### Contournements propres à cet environnement (non livrés)

1. `K3D_IMAGE_TOOLS=rancher/k3d-tools:5.3.0` (Docker Hub) car `ghcr.io/k3d-io/k3d-tools` est
   inaccessible. Le loadbalancer k3d (`k3d-proxy`, ghcr.io) a été supprimé de la configuration
   livrée : avec un seul serveur, les ports sont publiés directement sur `server-0` (option
   `disableLoadbalancer`), le ServiceLB de k3s relaie vers Traefik. Testé et retenu.
2. Images du cluster (pause, coredns, traefik, klipper-lb, etc.) pré-chargées dans les nœuds
   (`docker save | ctr -n k8s.io images import`), le containerd de k3s ne passant pas par le
   proxy de l'environnement.
3. Noyau refusant d'abaisser `oom_score_adj` : `restrict_oom_score_adj = true` ajouté à containerd
   (`config-v3.toml.d/`) dans les nœuds. Sans objet sur un poste normal.
4. Hôte en cgroup v1 : `--kubelet-arg=fail-cgroupv1=false` (ce point est **livré** dans
   `demarrer.sh`, activé seulement si Docker signale cgroup v1).

### Ce que le bac à sable a prouvé, et ce qu'il n'a pas prouvé

| Hypothèse | Statut |
|---|---|
| Traefik intégré à k3s remplace Ingress NGINX avec des `Ingress` standard + Middleware + TLSOption | **Prouvé** |
| HTTPS forcé (301), TLS 1.2 minimum, SNI strict, HSTS 1 an et en-têtes de sécurité | **Prouvé** |
| NetworkPolicies appliquées par k3s (kube-router), refus par défaut + DNS + Traefik → 8080 | **Prouvé**, avec la réserve de la fenêtre au démarrage d'un pod (§6) |
| PSA `restricted` compatible avec une appli non-root durcie et bloquant un pod non durci | **Prouvé** |
| Chaîne `pme-selfsigned` → `pme-ca` → `pme-ca-issuer` valide pour l'API cert-manager v1.21.3 | **Prouvé** (validation serveur des CRD) |
| cert-manager émet réellement les certificats et l'annotation d'Ingress fonctionne | **Non prouvé ici** : à exécuter par le Lead Dev (`demarrer.sh` puis `verifier.sh`) |
| Démarrage en une commande sur un poste avec Internet | **Non prouvé ici** (environnement filtré) : à exécuter par le Lead Dev |

## 8. Test intégré des trois bacs à sable (orchestrateur, 2026-12-16)

Cluster `pme-t10` recréé avec les mêmes contournements d'environnement (§7), puis `socle/`,
TLSOption, middleware, `keycloak/`, `rabbitmq/` appliqués ; `troc-service` (jar du sprint,
image locale non-root, `readOnlyRootFilesystem`) déployé dans `pme-app` derrière un Ingress
`troc.pme.localhost` (manifeste jetable : le chart Helm arrive en T14). TLS par une CA openssl
qui reproduit `pme-ca` (cert-manager indisponible ici).

| Contrôle | Résultat |
|---|---|
| Keycloak et RabbitMQ démarrent sous PSA `restricted` | OK (1/1 Ready) ; RabbitMQ : utilisateurs `troc` et `admin-pme` créés depuis le Secret, files quorum `troc.notifications` et `.dlq` présentes |
| Découverte OIDC par Traefik en HTTPS | `issuer` = `https://auth.pme.localhost/realms/pme` ; console d'administration : 404 ; HSTS, nosniff, DENY présents |
| Jeton `nadia_mod` (client `troc-tests`) | `aud` contient `troc-service`, rôles `membre`, `moderateur` |
| API par Traefik : sans jeton / `lucie_m` sur `/moi` / `lucie_m` sur route modérateur / `nadia_mod` sur route modérateur | 401 / 200 / 403 / 200 |
| Publication `FIGURINES` puis `BD` par `nadia_mod` | 202, « publiée et confirmée » puis « reçue » par le consommateur en ~30 ms et ~1 ms, clés `annonce.publiee.figurines` et `annonce.publiee.bd` |
| Zones : pod de `pme-app` vers RabbitMQ 5672 et Keycloak 8080 | joint / joint |
| Zones : pod de `pme-outillage` vers RabbitMQ 5672 et Keycloak 8080 | bloqué / bloqué |

Constat remonté au code : un membre sans rôle qui envoyait un corps invalide recevait 400 au lieu
de 403 (validation avant `@PreAuthorize`) ; corrigé par un contrôle de rôle dans la chaîne de
filtres (contrat : 401, puis 403, puis 400). Cluster supprimé après le test.
