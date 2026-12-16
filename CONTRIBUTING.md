# Contribuer

Ce dépôt suit un flux **trunk-based** léger : `main` est toujours déployable, tout passe par
une pull request courte, relue et verte.

## Branches

| Préfixe | Usage | Exemple |
|---|---|---|
| `main` | Branche protégée, toujours verte et déployable | — |
| `feat/` | Nouvelle fonctionnalité (user story) | `feat/US1-depot-annonce` |
| `fix/` | Correction de bug | `fix/T17-validation-categorie` |
| `chore/` | Outillage, dépendances, configuration | `chore/T15-sonar` |
| `docs/` | Documentation et livrables | `docs/T09-c4-conteneurs` |
| `infra/` | Kubernetes, Helm, pipeline | `infra/T24-helm-chart` |
| `spike/` | Bac à sable jetable (jamais fusionné tel quel) | `spike/T11-keycloak` |
| `claude/` | Branche ouverte par un agent IA | `claude/sprint-0` |

Règles :

- Une branche = une tâche du backlog (`Txx`) ou une user story (`USx`), durée de vie < 3 jours.
- On rebase sur `main` avant de demander la revue ; on fusionne en **squash merge**.
- Pas de push direct sur `main` (ruleset GitHub : PR obligatoire, checks CI requis, ni force-push ni
  suppression, aucun contournement). Aucune approbation GitHub n'est exigée car le dépôt n'a qu'un
  compte ; la revue selon le niveau (ci-dessous) est tracée dans la PR.

## Commits

Format [Conventional Commits](https://www.conventionalcommits.org/fr/) avec la référence de tâche :

```
<type>(<portée>): <résumé à l'impératif>

[corps facultatif : le pourquoi, pas le comment]

Refs: T17
```

Types : `feat`, `fix`, `docs`, `test`, `refactor`, `chore`, `ci`, `build`, `perf`, `sec`.
Portées courantes : `troc`, `infra`, `ci`, `docs`, `adr`.

## Pull requests

1. Remplir le [modèle de PR](.github/pull_request_template.md) (tâche, niveau de complexité, tests, sécurité).
2. La CI doit être verte (build, tests, couverture ≥ 70 % sur le service).
3. Revue selon le niveau de la tâche (voir [`CLAUDE.md`](CLAUDE.md#niveaux-de-complexité)) :
   - **N1** : relecture de l'orchestrateur.
   - **N2** : revue de l'orchestrateur + lecture du diff par le Lead Dev.
   - **N3** : second avis d'un agent N3 contradicteur + validation du Lead Dev (gate obligatoire).
4. Toute décision d'architecture donne lieu à un [ADR](docs/adr/README.md).

## Code

- Java 21, Spring Boot ; formatage via `.editorconfig` (4 espaces, LF).
- Paquets par fonctionnalité sous `fr.pme.troc` (`api`, `domain`, `infrastructure`, `config`).
- Pas de secret dans le code ni dans Git : variables d'environnement, Secrets Kubernetes ou GitHub.
- Chaque endpoint exposé a au moins un test (unitaire ou d'intégration) dans la même PR.

## Definition of Done

Voir [docs/conventions/definition-of-done.md](docs/conventions/definition-of-done.md).
