# Contrats d'interface du troc

- **Tâche** : T09 (issue #15) — niveau N3
- **Statut** : figé au sprint 3, en attente de la gate N3 du Lead Dev ([ADR-0014](../adr/0014-contrat-api-design-first.md), Proposé)
- **Source des règles** : [L5 backlog §2 à §6](../exigences/L5-backlog-troc.md), décisions du Lead Dev du 2026-12-16 ([sprint 2](../sprints/sprint-2.md))

## Fichiers

| Fichier | Contenu | Format |
|---|---|---|
| [troc-api-v1.yaml](troc-api-v1.yaml) | API REST de `troc-service` : 8 routes, schémas, erreurs, sécurité | OpenAPI 3.1 |
| [evenements/annonce-publiee.schema.json](evenements/annonce-publiee.schema.json) | Message `AnnoncePubliee` publié sur RabbitMQ | JSON Schema 2020-12 |

Ces fichiers sont la **référence**. Le code (T17, T18, T19) les implémente ; les tests
d'acceptation (T21) vérifient que le code les respecte. En cas d'écart, on corrige le code,
ou on change le contrat par la procédure ci-dessous. On ne laisse jamais les deux diverger.

## Les routes en un coup d'oeil

| Méthode et route | Rôle | Succès | Erreurs |
|---|---|---|---|
| `POST /api/v1/annonces` | membre | 201 + `Location` | 400, 401 |
| `GET /api/v1/annonces/{id}` | membre | 200 | 401, 404 |
| `GET /api/v1/annonces?categorie=&type=&page=&taille=` | membre | 200 (publiées seulement) | 400, 401 |
| `GET /api/v1/annonces/en-attente` | moderateur | 200 (plus anciennes d'abord) | 401, 403 |
| `POST /api/v1/annonces/{id}/moderation` | moderateur | 200 | 400, 401, 403, 404, 409 |
| `PUT /api/v1/membres/moi/centres-interet` | membre | 200 | 400, 401 |
| `GET /api/v1/membres/moi/centres-interet` | membre | 200 | 401 |
| `GET /api/v1/membres/moi/notifications` | membre | 200 | 401 |

Trois règles de sécurité à savoir expliquer :

1. **404 plutôt que 403** : une annonce non publiée d'un autre membre répond 404, pour ne pas
   révéler qu'elle existe (OWASP API1:2023).
2. **Pas d'auto-modération** : un modérateur qui modère sa propre annonce reçoit 403, type
   `.../erreurs/auto-moderation` (séparation des rôles, décision du Lead Dev).
3. **409 sur statut final** : `PUBLIEE` et `REFUSEE` sont finaux ; une seconde décision, ou la
   perdante de deux décisions simultanées, reçoit 409.

L'ordre des contrôles (401, 403 rôle, 400, 404, 403 auto-modération, 409) est écrit dans la
description de l'OpenAPI.

## Règles de versionnement

Le numéro de version de l'API est dans le chemin : `/api/v1`. Le champ `info.version` du
fichier suit le versionnement sémantique (`1.0.0`).

| Type de changement | Exemples | Effet |
|---|---|---|
| **Compatible** (mineur, `1.x.0`) | Nouvelle route ; nouveau champ **facultatif** en entrée ; nouveau champ en sortie ; nouveau paramètre facultatif | Reste en `/api/v1`. PR relue (N2), contrat modifié **avant** le code |
| **Correction** (`1.0.x`) | Description, exemple, faute de frappe | PR N1 |
| **Cassant** | Supprimer ou renommer un champ ou une route ; rendre un champ obligatoire ; resserrer une borne ; retirer une valeur d'énumération ; changer un code de retour ou un type | **`/api/v2` + ADR** validé par le Lead Dev. `/api/v1` reste servi pendant une période de transition fixée dans l'ADR |

Cas particuliers :

- **Ajouter une valeur d'énumération** (par exemple une catégorie) est traité comme **cassant**
  pour les clients qui valident strictement ; en V1 le seul client est le front Thymeleaf du même
  déployable, donc on l'accepte en mineur, avec mention dans la PR.
- Les clients doivent **ignorer les champs inconnus** en sortie (lecteur tolérant).

## Règles pour l'événement `AnnoncePubliee`

- Exchange `annonces` (topic, durable), vhost `pme`, clé `annonce.publiee.<categorie en minuscules>`.
- `additionalProperties: false` : tout nouveau champ passe par une PR relue, pour vérifier qu'il
  ne fait pas entrer de donnée personnelle (minimisation RGPD).
- Changement cassant de l'événement : nouveau type (`AnnoncePublieeV2`, header `type`) ou
  nouvelle clé de routage, publiés **en parallèle** de l'ancien le temps de migrer les
  consommateurs, et un ADR.
- Le consommateur est **idempotent** : un même `evenementId` ou un même couple (membre, annonce)
  ne crée qu'une notification ([ADR-0012](../adr/0012-outbox-et-consommateur-idempotent.md)).

## Vérifications

- Validation syntaxique de l'OpenAPI : passée par l'orchestrateur à un validateur OpenAPI 3.1.
- Lint automatique en CI (Spectral, Redocly) et validation des réponses dans les tests
  (validateur OpenAPI pour RestAssured) : **proposition, ADR requise** (outils hors stack).
