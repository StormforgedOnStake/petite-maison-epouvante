# ADR-0014 : Figer le contrat d'API en design-first (OpenAPI 3.1, /api/v1)

- **Statut** : Proposé
- **Date** : 2026-12-16
- **Décideur** : Lead Dev (gate N3) ; rédigé par : agent-archi
- **Tâche** : T09 (impact T17, T18, T19, T21, T22)

## Contexte

Le contrat du troc (routes, énumérations, bornes, codes d'erreur) a été proposé dans le
[L5 backlog §2](../exigences/L5-backlog-troc.md) et validé par le Lead Dev le 2026-12-16. Il
reste une description en tableau : pas de schéma vérifiable par un outil.

Le code est en grande partie écrit par des agents IA, en parallèle (T17, T18, T19). Sans
contrat formel, chaque agent peut réinterpréter un nom de champ ou un code d'erreur, et les
tests d'acceptation (T21) n'ont pas de référence unique. Le Lead Dev doit aussi pouvoir
expliquer l'API au jury sans lire le code.

## Décision

Le contrat est écrit **avant le code** (design-first) dans
[`docs/api/troc-api-v1.yaml`](../api/troc-api-v1.yaml), au format **OpenAPI 3.1**, et figé
au sprint 3.

- Préfixe de version dans le chemin : **`/api/v1`**.
- Erreurs au format **RFC 9457** (`application/problem+json`) avec `errors[]` (`champ`, `message`).
- Sécurité : jeton **bearer JWT** ; rôle exigé par opération dans l'extension `x-roles`.
- Événement RabbitMQ décrit en **JSON Schema 2020-12** :
  [`annonce-publiee.schema.json`](../api/evenements/annonce-publiee.schema.json).
- Règles de changement : [`docs/api/README.md`](../api/README.md). Un **changement cassant**
  impose **`/api/v2` et un nouvel ADR**.

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. Design-first, OpenAPI 3.1 figé (retenue)** | Une référence unique pour les agents, les tests et le jury ; revue du contrat avant le code ; OpenAPI 3.1 est aligné sur JSON Schema 2020-12 (même langage pour l'API et l'événement) | Le contrat et le code peuvent diverger si rien ne le vérifie automatiquement |
| B. Code-first (contrat généré depuis les annotations, springdoc) | Contrat toujours à jour avec le code | Nouvelle dépendance (ADR) ; le contrat est subi, pas revu ; il n'existe qu'une fois le code écrit |
| C. Tableau Markdown seul (L5 §2) | Déjà fait, lisible | Non vérifiable par un outil ; schémas et bornes incomplets |
| D. Versionner par en-tête (`Accept: application/vnd...v1+json`) | URL stables | Moins visible, plus dur à tester et à expliquer ; le routage par chemin suffit |

## Conséquences

- **Positives** : T17, T18, T19 et T22 partent du même fichier ; les scénarios Gherkin
  (L5) et le contrat utilisent les mêmes noms ; les règles de sécurité (404 plutôt que 403,
  auto-modération en 403, 409 sur statut final, ordre des contrôles) sont écrites une fois.
- **Négatives** : risque de dérive contrat / code. En V1, la conformité est vérifiée par les
  tests d'acceptation Cucumber / RestAssured (T21) qui reprennent les codes et les champs. Un
  contrôle automatique (lint du contrat, validation des réponses contre l'OpenAPI) est une
  **proposition, ADR requise** (outils hors stack).
- **Choix faits dans le contrat, hors L5** : la file d'attente et les notifications renvoient
  au plus 50 éléments sans paramètre de pagination (pour garder les codes d'erreur de L5) ;
  un identifiant mal formé renvoie 404 ; tri des annonces publiées par date de publication
  décroissante. Ils sont signalés au Lead Dev.
- **À surveiller** : toute PR qui modifie un DTO sans modifier le contrat est refusée en revue.

## Sources

- OpenAPI Specification 3.1.0 : https://spec.openapis.org/oas/v3.1.0
- RFC 9457, Problem Details for HTTP APIs : https://www.rfc-editor.org/rfc/rfc9457
- RFC 6750, Bearer Token Usage : https://www.rfc-editor.org/rfc/rfc6750
- JSON Schema 2020-12 : https://json-schema.org/draft/2020-12
- Référence commune du sprint 3, section « Contrat d'API » ; [L5 backlog](../exigences/L5-backlog-troc.md) §2 à §6 ; décisions du Lead Dev du [sprint 2](../sprints/sprint-2.md).
