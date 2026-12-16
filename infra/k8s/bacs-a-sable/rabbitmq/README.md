# Bac à sable 3 (T12) : RabbitMQ sur Kubernetes + publication / consommation réelle

> Tâche T12 (issue #18), sprint 3. Bac à sable **jetable** : il prouve que `troc-service` publie et
> consomme réellement l'événement `AnnoncePubliee` (US3, ADR-0005) avant d'écrire les manifestes de
> production (T24) et l'outbox (T19). Rien ici n'est déployé en cible.

## 1. Ce qu'il faut savoir avant de commencer

1. **Le client est AMQP 0-9-1 (Spring AMQP classique).** `pom.xml` contient
   `spring-boot-starter-rabbitmq` : `RabbitTemplate`, `@RabbitListener`, « publisher confirms »,
   propriétés `spring.rabbitmq.*`. RabbitMQ 4 sert aussi AMQP 1.0 sur le même port 5672, mais ce
   n'est pas ce qu'utilise le code. Conséquences, toutes appliquées :
   - variables `SPRING_RABBITMQ_HOST/PORT/USERNAME/PASSWORD/VIRTUAL_HOST` (vhost par défaut `pme`) ;
   - publication : `publisher-confirm-type=correlated`, `publisher-returns=true`, `template.mandatory=true` ;
     l'appel attend la confirmation du broker (5 s au plus) et échoue sur nack, message non routé
     (retourné `NO_ROUTE`) ou délai dépassé ;
   - consommation : `@RabbitListener(queues = "troc.notifications")`, acquittement automatique ;
     message invalide -> `AmqpRejectAndDontRequeueException` -> DLQ ; erreur inattendue -> nack avec
     remise, bornée par `x-delivery-limit` de la file quorum ;
   - **pas de `RabbitAdmin`** (`spring.rabbitmq.dynamic=false`) : la topologie est créée **uniquement**
     par `definitions.json` (le compte `troc` n'a pas le droit de déclarer, moindre privilège). Le
     conteneur d'écoute ne fait qu'une déclaration passive de la file, que `troc` (configure `^$`) peut faire ;
   - reconnexion : le conteneur d'écoute retente toutes les 5 s, le `CachingConnectionFactory` se
     reconnecte à la publication suivante ; rien de spécifique dans le code.
   *Historique : une première version en AMQP 1.0 (`spring-boot-starter-amqp`) a été abandonnée le
   2026-12-16 : le starter du pom avait été mal choisi, et le client 1.0 n'a ni confirms natifs, ni
   rejet vers la DLQ sans contournement (issue « modified » à poser à la main), ni reconnexion
   automatique par défaut. Le 0-9-1 est plus mûr, plus documenté et plus simple à expliquer.*
2. **Aucun secret dans le dépôt.** Les mots de passe vivent dans un Secret Kubernetes créé par
   commande ; `definitions.json` ne contient ni utilisateur ni hash de mot de passe.
3. **Démarrage sans broker et santé.** Avec `TROC_MESSAGERIE_ACTIF=true` et un broker absent, le service
   **démarre** (le conteneur d'écoute retente en arrière-plan) et la publication échoue en 503. La santé
   `rabbit` d'Actuator n'existe que si la messagerie est active ; elle fait passer `/actuator/health` en
   DOWN (visible pour le diagnostic) mais **ne figure pas** dans le groupe `readiness`
   (`management.endpoint.health.group.readiness.include=readinessState`). Choix : un broker en panne ne doit pas
   retirer le pod du Service ni le faire redémarrer ; la messagerie est asynchrone et se rétablit seule.
   À rediscuter en T24 (probes) : une alerte sur la santé `rabbit` suffit, sans toucher à la readiness.

## 2. Contenu du dossier

| Fichier | Rôle |
|---|---|
| `statefulset.yaml` | RabbitMQ `4.4.2-management-alpine` (étiquette + empreinte), 1 réplique, PVC 1 Gi, UID 999 non-root, PSA `restricted`, système de fichiers racine en lecture seule, sondes `rabbitmq-diagnostics` |
| `service.yaml` | Service ClusterIP, **5672 seulement** (la console 15672 n'est jamais publiée) |
| `networkpolicies.yaml` | Entrée `pme-donnees:5672` depuis `pme-app` ; sortie `pme-app` vers `pme-donnees` (pods RabbitMQ) sur 5672 |
| `kustomization.yaml` | Assemble le tout et génère les 2 ConfigMaps (suffixe de hachage : une modification redémarre le pod) |
| `config/20-pme.conf` | `default_vhost = pme`, `loopback_users.guest = true`, `load_definitions`, journaux **JSON** sur stdout |
| `config/definitions.json` | Vhost `pme`, exchanges `annonces` (topic) et `annonces.dlx` (fanout), files quorum `troc.notifications` (DLX + `x-delivery-limit` 3) et `troc.notifications.dlq`, 2 liaisons, politique de rétention 30 jours de la DLQ. **Aucun utilisateur** |
| `config/entrypoint.sh` | Lance la création des utilisateurs en arrière-plan puis `exec` du serveur (PID 1) |
| `config/creer-utilisateurs.sh` | Crée / met à jour `troc` et `admin-pme` avec `rabbitmqctl` à partir du Secret ; supprime `guest` |

### Topologie (identique à la référence du sprint et au JSON Schema)

```
troc-service ──publie──► annonces (topic, durable)
                            │  clé : annonce.publiee.<categorie en minuscules>
                            ▼  liaison annonce.publiee.#
                     troc.notifications (quorum, x-delivery-limit=3, DLX annonces.dlx) ──► ConsommateurAnnoncePubliee
                            │  rejet, ou 3 remises échouées
                            ▼
                     annonces.dlx (fanout) ──► troc.notifications.dlq (quorum, TTL 30 jours)
```

### Choix à connaître pour la soutenance

| Choix | Raison |
|---|---|
| Utilisateurs créés par script au démarrage, pas dans `definitions.json` | Un utilisateur importé exige un hash de mot de passe : il serait versionné (donc volable hors-ligne). Ici le mot de passe n'existe que dans le Secret et en mémoire. |
| `default_vhost = pme` | Le code précise le vhost (`spring.rabbitmq.virtual-host`, défaut `pme`) ; la configuration du broker est la seconde ceinture. |
| `troc` : configure `^$`, écriture `^annonces$`, lecture `^troc\.notifications$` | Moindre privilège : l'application ne peut ni déclarer, ni lire la DLQ. T19 pourra élargir (relecture de la DLQ). |
| `admin-pme` (tag `administrator`) | Seul accès à la console, par `port-forward`. Le compte `guest` est supprimé. |
| DLQ en TTL 30 jours (politique) | Les messages ne contiennent aucune donnée personnelle (ni titre, ni auteur : identifiants, catégorie, type, date) ; durée de conservation bornée malgré tout (minimisation RGPD). |
| `enableServiceLinks: false` | Le Service `rabbitmq` injecterait `RABBITMQ_PORT=tcp://…` dans le pod, en collision avec les variables `RABBITMQ_*` du serveur. |
| UID 999 | Imposé par la tâche ; l'utilisateur `rabbitmq` de l'image alpine est l'UID 100, mais l'image tolère tout UID non-root (vérifié avec `--user 999:999 --read-only`, voir §6). |
| `readOnlyRootFilesystem` | Vérifié : RabbitMQ n'écrit que dans `/var/lib/rabbitmq` (PVC) et `/tmp` (emptyDir en mémoire). |
| **delivery-limit 3 = 4 livraisons** | `x-delivery-limit` compte les **remises** après la 1re livraison : un message qui échoue toujours est livré 1 + 3 = 4 fois, puis part en DLQ (mesuré, §6). Pour 3 livraisons au total, mettre `x-delivery-limit: 2`. |
| Échec de traitement = exception ordinaire (nack + remise) | `default-requeue-rejected` reste à `true` (défaut) : une exception qui sort du listener remet le message en file ; en 0-9-1 le nack avec remise **est compté** par la file quorum (mesuré : en-tête `x-delivery-count` 1, 2, 3 puis DLQ). Les messages invalides, eux, sont rejetés explicitement. **Piège** : cela ne borne que sur une file quorum ; sur une file classique la remise serait infinie. Pas de délai entre deux remises (les 4 livraisons ont lieu en quelques ms) : un back-off éventuel serait à ajouter en T19. |

## 3. Prérequis

Le bac à sable 1 (T10) en marche (`../scripts/demarrer.sh`) : namespaces, PSA, NetworkPolicies de base.
Puis, côté poste : `kubectl` (contexte `k3d-pme-t10`), `openssl`, `curl`, `jq`.

## 4. Mode d'emploi pas à pas (cluster k3d)

Depuis `infra/k8s/bacs-a-sable` :

```bash
# 1. Secret (jamais en fichier). <(...) et printf (commande interne) : les mots de passe
#    n'apparaissent ni dans la liste des processus ni dans l'historique.
kubectl --context k3d-pme-t10 -n pme-donnees create secret generic rabbitmq-identifiants \
  --from-env-file=<(printf 'troc-mot-de-passe=%s\nadmin-mot-de-passe=%s\n' "$(openssl rand -hex 24)" "$(openssl rand -hex 24)")

# 2. Manifestes
kubectl --context k3d-pme-t10 apply -k rabbitmq
kubectl --context k3d-pme-t10 -n pme-donnees rollout status statefulset/rabbitmq --timeout=5m
```

Contrôler que le broker est prêt et que la topologie est là :

```bash
kubectl --context k3d-pme-t10 -n pme-donnees exec rabbitmq-0 -- rabbitmqctl list_queues -p pme name type arguments
kubectl --context k3d-pme-t10 -n pme-donnees exec rabbitmq-0 -- rabbitmqctl list_users
```

Attendu : deux files `quorum` ; utilisateurs `admin-pme [administrator]` et `troc []`, pas de `guest`.

### 4.1 Console de gestion (par port-forward uniquement)

```bash
kubectl --context k3d-pme-t10 -n pme-donnees port-forward statefulset/rabbitmq 15672:15672
# puis http://localhost:15672 ; compte admin-pme ; mot de passe :
kubectl --context k3d-pme-t10 -n pme-donnees get secret rabbitmq-identifiants -o jsonpath='{.data.admin-mot-de-passe}' | base64 -d; echo
```

### 4.2 Faire tourner troc-service contre ce RabbitMQ

`troc-service` n'est pas encore déployé dans le cluster (T24) : on le lance sur le poste, via un port-forward.

```bash
# terminal 1
kubectl --context k3d-pme-t10 -n pme-donnees port-forward svc/rabbitmq 5672:5672

# terminal 2 (Keycloak local ou k3d : voir ../../keycloak/README.md ; les routes de bac à sable exigent un jeton)
cd services/troc-service
export TROC_MESSAGERIE_ACTIF=true TROC_BAC_A_SABLE_ACTIF=true
export SPRING_RABBITMQ_HOST=localhost SPRING_RABBITMQ_USERNAME=troc
export SPRING_RABBITMQ_PASSWORD=$(kubectl --context k3d-pme-t10 -n pme-donnees get secret rabbitmq-identifiants -o jsonpath='{.data.troc-mot-de-passe}' | base64 -d)
./mvnw spring-boot:run
```

Publier (jeton d'un modérateur, voir `infra/keycloak/README.md` §3) :

```bash
curl -s -X POST localhost:8080/api/v1/bac-a-sable/annonce-publiee \
  -H "Authorization: Bearer $JETON" -H 'Content-Type: application/json' \
  -d '{"categorie":"FIGURINES","type":"ECHANGE"}'
# -> 202 {"evenementId":"…","annonceId":"…","cleRoutage":"annonce.publiee.figurines"}
```

Le journal de `troc-service` doit montrer `AnnoncePubliee publiée et confirmée` puis
`AnnoncePubliee reçue : … delaiMs=…` (délai depuis `publieeLe`). Un simple membre reçoit 403, sans jeton 401.

### 4.3 Vérifier les NetworkPolicies (à exécuter sur le cluster)

Pod éphémère conforme à PSA `restricted` (busybox) : l'entrée AMQP doit passer depuis `pme-app`,
et seulement 5672.

```bash
SURCHARGE='{"spec":{"securityContext":{"runAsNonRoot":true,"runAsUser":65534,"seccompProfile":{"type":"RuntimeDefault"}},"containers":[{"name":"t","image":"busybox:1.37.0","command":["sh","-c","nc -zv -w3 rabbitmq.pme-donnees 5672; nc -zv -w3 rabbitmq.pme-donnees 15672; true"],"securityContext":{"allowPrivilegeEscalation":false,"capabilities":{"drop":["ALL"]}}}]}}'
# depuis pme-app : 5672 ouvert, 15672 bloqué
kubectl --context k3d-pme-t10 -n pme-app run nettest --rm -i --restart=Never --image=busybox:1.37.0 --overrides="$SURCHARGE"
# depuis pme-outillage (zone non autorisée) : 5672 doit être bloqué aussi
kubectl --context k3d-pme-t10 -n pme-outillage run nettest --rm -i --restart=Never --image=busybox:1.37.0 --overrides="$SURCHARGE"
```

À lire avec la réserve du démarrage d'un pod (fenêtre kube-router, voir `../README.md` §6) : attendre
une dizaine de secondes ou relancer.

### 4.4 Arrêter

```bash
kubectl --context k3d-pme-t10 delete -k rabbitmq
kubectl --context k3d-pme-t10 -n pme-donnees delete secret rabbitmq-identifiants
kubectl --context k3d-pme-t10 -n pme-donnees delete pvc -l app.kubernetes.io/name=rabbitmq   # le PVC survit au StatefulSet
```

## 5. Contrat de message et code (rappel)

Paquet `fr.pme.troc.notification` (réutilisé en T19) : `AnnoncePubliee` (record, contraintes du schéma
`docs/api/evenements/annonce-publiee.schema.json` contrôlées à la construction), `CodecAnnoncePubliee`
(JSON strict : propriété inconnue refusée, dates ISO 8601), `PublicateurAnnoncePubliee` (RabbitTemplate + confirms),
`ConsommateurAnnoncePubliee` (`@RabbitListener`), `TopologieMessagerie` (noms), `BacASableNotificationController`
(route `POST /api/v1/bac-a-sable/annonce-publiee`, **à retirer en T17/T19**). Tout est inactif sauf
si `TROC_MESSAGERIE_ACTIF=true` ; la route exige aussi `TROC_BAC_A_SABLE_ACTIF=true` et le rôle `moderateur`.

Propriétés du message publié : `content_type: application/json`, `message_id` = `evenementId`,
en-tête `type: AnnoncePubliee`, persistant, `timestamp` (précision 1 s en 0-9-1). Spring ajoute deux en-têtes techniques (`spring_returned_message_correlation`, `spring_listener_return_correlation`) pour associer un retour de message non routé à la publication : ils ne font pas partie du contrat.
Journalisation : l'événement ne porte ni titre ni auteur (identifiants, catégorie et type seulement).

## 6. Résultats obtenus le 2026-12-16

> La 1re version (AMQP 1.0) a été abandonnée le jour même (starter du pom mal choisi, voir §1) : tous les
> chiffres ci-dessous sont ceux de la version **AMQP 0-9-1** (`spring-boot-starter-rabbitmq`, Spring AMQP 4.2.0).

Exécutés par l'agent de développement dans un environnement Linux de CI (Docker, Java 21),
**sans cluster Kubernetes** : le broker a tourné en **conteneur Docker avec les mêmes fichiers**
(`config/`) et les mêmes contraintes que le pod (`--user 999:999 --read-only --cap-drop ALL
--security-opt no-new-privileges`, `/tmp` en tmpfs, volume de données). Keycloak 26.8.3 (realm `pme`
importé) et `troc-service` (jar, `TROC_MESSAGERIE_ACTIF=true`) tournaient sur la même machine. Les mots de
passe ont été générés aléatoirement (`openssl rand`), placés dans des fichiers temporaires `chmod 600`
hors du dépôt, puis supprimés.

### 6.1 Ce qui a réellement tourné

| Preuve | Commande / action | Résultat |
|---|---|---|
| Image | `rabbitmq:4.4.2-management-alpine` | empreinte `sha256:53c360f1…` (celle du manifeste) |
| Démarrage du broker (UID 999, racine en lecture seule) | `docker run … --entrypoint /scripts/entrypoint.sh` | définitions importées, utilisateurs `troc` et `admin-pme` prêts ≈ 15 s après le lancement du conteneur |
| Topologie | `rabbitmqctl list_queues -p pme name type arguments` | `troc.notifications` quorum `x-dead-letter-exchange=annonces.dlx`, `x-delivery-limit=3` ; `troc.notifications.dlq` quorum |
| Droits de `troc` (`^$` / `^annonces$` / `^troc\.notifications$`) | démarrage du jar | consommateur attaché (1 consommateur sur `troc.notifications`) : la déclaration passive de la file passe sans droit « configure » |
| **Démarrage SANS broker** | broker arrêté, jar lancé avec `TROC_MESSAGERIE_ACTIF=true` | `Started TrocServiceApplication in 2.7 s` ; `/actuator/health/readiness` **200 UP**, `/liveness` 200, `/actuator/health` **503 DOWN** (santé `rabbit`) ; publication -> **503** `messagerie-indisponible` en 0,26 s ; journal : « Consumer raised exception » toutes les 5 s ; broker démarré -> consommateur attaché sans redémarrer le service, `/actuator/health` repasse **200**, publication 202 |
| Publication confirmée -> consommation | `POST /api/v1/bac-a-sable/annonce-publiee`, jeton `nadia_mod` (Keycloak réel) | HTTP 202 ; journal `publiée et confirmée` puis `reçue` |
| **Délai publication -> consommation** | 60 publications (6 catégories) enchaînées, HTTP 202 pour les 60 | min 2 ms, **médiane 3 ms, p95 7 ms**, max 69 ms, moyenne 4,9 ms. Mesuré entre `publieeLe` (posé par le contrôleur, ms) et la fin du traitement dans le consommateur, même machine (pas d'écart d'horloge). Le max est la **toute première** publication, à froid (connexion + canal) ; les 59 suivantes vont de 2 à 7 ms |
| **Bonne clé par catégorie** | 60 publications : 10 par catégorie | clés journalisées `annonce.publiee.figurines`, `bd`, `films`, `jeux`, `affiches`, `autre` (10 chacune) ; file temporaire liée à `annonce.publiee.bd` : sur 3 publications (BD, FIGURINES, BD) elle en a reçu **2** (les 2 BD) |
| Propriétés sur le fil (API de gestion) | file temporaire liée à `annonce.publiee.films` | `routing_key=annonce.publiee.films`, `message_id` = `evenementId`, `content_type=application/json`, `delivery_mode=2`, en-tête `type=AnnoncePubliee`, `timestamp` (secondes), corps JSON du schéma ; + 2 en-têtes techniques `spring_*_correlation` |
| **Message non routé** | liaison `annonce.publiee.#` retirée, publication JEUX | HTTP **503** ; journal : `publication non routée … NO_ROUTE` (return `mandatory`, puis ack du broker : le return prime) ; liaison rétablie, publication suivante 202 |
| **Messages invalides -> DLQ** | publication par la console (compte admin) : texte non JSON, catégorie `VELOS`, propriété `email` en trop | 3 rejets journalisés (`StreamReadException`, `InvalidFormatException`, `UnrecognizedPropertyException`) ; `troc.notifications.dlq` **3**, `troc.notifications` 0 ; en-tête `x-death` : `reason=rejected`, file d'origine `troc.notifications` |
| **Livraisons réelles avec `x-delivery-limit` 3** | test manuel `BrokerReelManuelTest` (traitement qui échoue toujours), 12 messages, exécuté 2 fois | **48 livraisons = 12 × (1 + 3)** à chaque exécution ; `x-delivery-count` observé : absent, 1, 2, 3 (12 fois chacun) ; puis **12 messages en DLQ**, file vide. Le nack avec remise de 0-9-1 est donc bien compté par la file quorum |
| **Redémarrage du broker** | `docker restart` du broker pendant que `troc-service` tourne | publication en 503 pendant ≈ 1 s (broker injoignable), **202 dès t+4 s**, consommateur ré-attaché à **t+9 s** (intervalle de reprise de 5 s du conteneur), sans redémarrer le service ni code de reconnexion maison |
| Build | `cd services/troc-service && ./mvnw -B -ntp verify` | **BUILD SUCCESS**, 87 tests dont 1 ignoré (le test manuel, conditionné par `TROC_TEST_BROKER_ACTIF=true`), couverture JaCoCo lignes **99,1 %** (seuil 70 % inchangé) |

### 6.2 Ce qui n'a PAS été prouvé

- **Aucun manifeste n'a été appliqué sur un cluster** (pas de k3d ici) : seul le rendu `kubectl kustomize`
  et l'analyse YAML avaient été faits à la 1re livraison (les manifestes n'ont pas changé depuis).
  À exécuter par l'orchestrateur : §4 (démarrage, sondes, PVC `local-path`, admission PSA, Secret) et §4.3
  (NetworkPolicies : entrée `pme-app` -> 5672 et blocage ailleurs).
- Le **PVC** (permissions `fsGroup: 999` sur le volume `local-path` de k3s) : reproduit seulement par un
  volume Docker.
- **Charge** : seul le débit de 60 messages séquentiels a été observé. Pas de test de nack (refus du broker),
  seulement du return (message non routé) : le nack est couvert par un test unitaire.
- Les remises après échec n'ont **pas de délai** (4 livraisons en quelques ms) ; un back-off serait à ajouter.
- Les mots de passe traversent `rabbitmqctl` en argument (visibles par `ps` *dans* le conteneur seulement).

### 6.3 Nettoyage

Conteneurs `rmq-t12` et `kc-t12` supprimés ; volume Docker de données supprimé ; fichiers temporaires de mots de
passe supprimés ; aucun secret dans le dépôt.
