# Sprint 3 — Architecture C4, zones de sécurité, bacs à sable et contrat d'API

Sprint planifié du 25 janvier au 5 février 2027 (jalon J2 le 5 février), réalisé par
anticipation le 16 décembre 2026. Tâches : T09 à T12 (jalon GitHub
[S3](https://github.com/StormforgedOnStake/petite-maison-epouvante/milestone/3)).

## Périmètre réalisé

| Tâche | Livrable | Fichiers principaux |
|---|---|---|
| T09 Architecture C4 avec zones de sécurité | L6 | [`docs/architecture/`](../architecture/README.md) (contexte, conteneurs, déploiement, [zones et flux](../architecture/zones-securite.md), NIS 2), ADR [0010](../adr/0010-traefik-remplace-ingress-nginx.md) à [0014](../adr/0014-contrat-api-design-first.md) |
| Contrat d'API figé (décision 1 du sprint 2) | L6 | [`docs/api/troc-api-v1.yaml`](../api/troc-api-v1.yaml) (OpenAPI 3.1), [schéma de l'événement](../api/evenements/annonce-publiee.schema.json) |
| T10 Bac à sable 1 : k3d + Traefik + cert-manager | L7 | [`infra/k8s/bacs-a-sable/`](../../infra/k8s/bacs-a-sable/README.md) |
| T11 Bac à sable 2 : Keycloak + Spring Security | L7 | [`infra/keycloak/`](../../infra/keycloak/README.md), `fr.pme.troc.securite` |
| T12 Bac à sable 3 : RabbitMQ | L7 | [`infra/k8s/bacs-a-sable/rabbitmq/`](../../infra/k8s/bacs-a-sable/rabbitmq/README.md), `fr.pme.troc.notification` |

Le rapport d'expérimentation (T13, S4) s'appuiera sur les sections « Résultats obtenus » des
trois README.

## Décisions prises par l'orchestrateur (délégation du Lead Dev, gate N3 à la fusion)

| Décision | Pourquoi | Trace |
|---|---|---|
| **Traefik remplace Ingress NGINX** | Le contrôleur Ingress NGINX est retiré depuis mars 2026 : plus de correctifs de sécurité. Traefik est déjà dans k3s | ADR-0010 (proposé) |
| Front Thymeleaf servi par `troc-service` | Un seul déployable, RGAA plus simple (H11) | ADR-0011 (proposé) |
| Outbox transactionnelle + consommateur interne idempotent | Aucun événement perdu entre la base et RabbitMQ, sans nouvelle techno | ADR-0012 (proposé) |
| Cible : OVHcloud Managed Kubernetes, Paris | Fournisseur français, données en UE, offre SecNumCloud disponible chez lui si besoin ; tarifs à vérifier en T24 | ADR-0013 (proposé) |
| Contrat d'API design-first, figé en `/api/v1` | Les tests (T21) et le code (T17-T19) partent du même contrat | ADR-0014 (proposé) |
| Noms RabbitMQ définitifs : exchange `annonces`, clé `annonce.publiee.<categorie>` | Corrige l'incohérence relevée au sprint 2 | Note ADR-0005 |
| Client Spring AMQP classique (0-9-1) | Le starter `spring-boot-starter-amqp` de Boot 4.2 est le client AMQP 1.0 : la 1re version de T12 demandait du code d'acquittement maison. Erreur de l'orchestrateur sur le pom, corrigée | Note ADR-0005 |
| Modérateur ≠ auteur : 403 `auto-moderation` | Décision 2 du sprint 2 | OpenAPI |

## Routage IA appliqué

| Tâche | Score (incert. / compos. / sécu / coût) | Niveau | Sous-agent (modèle) | Contrôle |
|---|---|---|---|---|
| T09 | 2/2/2/1 = 7 | N3 | agent-archi (Opus) | Contradicteur N3 + gate Lead Dev |
| T10 | 2/2/1/1 = 6 | N3 | agent-devops (Opus) | idem |
| T11 | 2/2/2/1 = 7 | N3 | agent-secu (Opus) | idem |
| T12 | 1/2/1/1 = 5 | N2 | agent-dev (Sonnet), **1 rejet** (cause : pom) | Revue orchestrateur + lecture du diff |
| Revue | — | N3 | agent contradicteur (Opus), lecture seule | — |

Les quatre briefs partageaient une **référence commune** (versions épinglées, noms d'hôtes,
zones, realm, topologie RabbitMQ, contrat) pour que des livrables écrits en parallèle restent
cohérents.

## Vérifications outillées de l'orchestrateur

- **OpenAPI** : Redocly CLI « valid » (4 avertissements : pas de licence, serveur local, et un
  faux positif sur un exemple `if/then` vérifié avec ajv) ; JSON Schema compilé avec ajv 2020.
- **Mermaid** : 6 diagrammes passés au parseur, 0 erreur (une erreur introduite pendant les
  corrections a été attrapée : point-virgule dans un message de séquence).
- **Build** : `./mvnw verify` vert, 91 tests (1 ignoré : test manuel contre un vrai broker),
  couverture de lignes 99,1 % (seuil 70 % inchangé).
- **Test intégré sur k3d** (détail : [bacs-a-sable §8](../../infra/k8s/bacs-a-sable/README.md)) :
  HTTPS par Traefik, jeton Keycloak, 401 / 200 / 403 / 200 selon les rôles, publication puis
  consommation de `AnnoncePubliee`, zones réseau (Z2 → Z3 autorisé, Z4 → Z3 bloqué).
  Ce test a trouvé un écart au contrat (400 avant 403), corrigé.

## Second avis contradicteur (N3) et suites données

| Constat | Gravité | Suite |
|---|---|---|
| L'événement portait `titre` et `auteurId` (le `sub`, donnée pseudonymisée) alors que L5 §6 exige un événement sans donnée personnelle | Bloquant | **Corrigé** : événement réduit à `evenementId`, `annonceId`, `categorie`, `type`, `publieeLe` ; le consommateur relit l'annonce en base |
| OTP annoncé « S3 » dans la section NIS 2 | Majeur | Corrigé : non configuré en bac à sable, à activer avant la production (T24) |
| Pas de 403 sur les routes « membre » de l'OpenAPI | Majeur | Corrigé (6 réponses ajoutées) |
| Ingress Keycloak exposant `/realms/master` | Majeur | Corrigé : seul `/realms/pme/` est routé |
| Scrape Prometheus sur le port applicatif 8080 | Majeur | Décidé : port de gestion dédié 8081 en T23 ; F09 non ouvert en S3 |
| ADR-0013 : « plan de contrôle sans surcoût » non sourcé | Majeur | Corrigé : marqué non vérifié, à sourcer en T24 |
| Un seul realm pour bac à sable et cible (`troc-tests` en mot de passe direct) | Majeur | **Action T24** : realm cible sans `troc-tests` + contrôle CI de dérive de la ConfigMap |
| Mots de passe visibles dans `ps`, cause d'erreur dans `WWW-Authenticate`, `x-delivery-limit` (4 livraisons et non 3), rétention outbox / audit, schéma du loadbalancer, alignement NIS 2 d/e | Mineurs | Corrigés |
| NetworkPolicies « tout pod de `pme-app` », `KC_PROXY_TRUSTED_ADDRESSES` large | Mineurs | Action T24 (sélecteurs par étiquette, adresses de Traefik) |

## NIS 2 dans l'architecture

L'analyse d'applicabilité est dans [NIS2-applicabilite.md](../securite/NIS2-applicabilite.md)
(probablement hors champ aujourd'hui, alignement volontaire). L'architecture montre, mesure par
mesure de l'article 21, quel composant porte quoi, et ce qu'elle fournit pour l'alerte à 24 h, la
notification à 72 h et le rapport à 1 mois : [zones-securite.md §6](../architecture/zones-securite.md).

## Ce qui reste à prouver par le Lead Dev (sur son poste, avec Internet)

1. `infra/k8s/bacs-a-sable/scripts/demarrer.sh` puis `verifier.sh` : émission réelle des
   certificats par cert-manager (impossible ici : images sur quay.io, bloqué).
2. Rejouer les sections « Résultats » de Keycloak et RabbitMQ sur ce cluster.

## Mesures (journal)

- I1 couverture : 99,1 % des lignes (212 / 214), seuil 70 %.
- I2 à I4 : non outillés (S4 à S7).

## Suite (S4)

T13 rapport d'expérimentation (L7), T14 chart Helm et image (avec `HEALTHCHECK`, issue #42),
T15 SonarQube. Retirer les routes `/api/v1/bac-a-sable/*` au plus tard en T17-T19.
