# Sprint 0 — Mise en place (16 décembre 2026)

Sprint de préparation avant le S1 du 4 janvier 2027 : le dépôt, les conventions et la chaîne
de base existent pour que S1-S8 se concentrent sur les livrables évalués.

## Périmètre réalisé

| Élément | Tâche du backlog | Fichiers |
|---|---|---|
| Structure monorepo | T02 | arborescence racine, [ADR-0003](../adr/0003-monorepo.md) |
| Conventions (branches, commits, PR, DoD) | T02 | `CONTRIBUTING.md`, `docs/conventions/`, `.github/` |
| Fichiers d'instructions des agents | T02 | `CLAUDE.md`, `.claude/agents/*.md` |
| Squelette Spring Boot + Dockerfile non-root | T14 (anticipé, sans Helm) | `services/troc-service/` |
| Architecture C4 (brouillon) + 8 ADR | T09 (amorcé) | `docs/architecture/`, `docs/adr/` |
| Pipeline CI de base | T15 (amorcé, sans Sonar) | `.github/workflows/ci.yml` |
| Dépendances locales | — | `infra/local/compose.yaml` |

## Routage IA appliqué

| Lot | Score (incert. / compos. / sécu / coût) | Niveau | Sous-agent |
|---|---|---|---|
| Structure, conventions, modèles GitHub | 0/1/0/0 = 1 | N1 | agent-devops |
| Squelette Spring Boot + tests de fumée | 0/1/0/1 = 2 | N1 | agent-dev |
| Pipeline CI de base | 1/2/1/0 = 4 | N2 | agent-devops |
| C4 + ADR | 1/2/2/2 = 7 | N3 | agent-archi → **gate Lead Dev** |

## Mesures

- `./mvnw verify` : 4 tests verts, couverture de lignes 81,8 % (seuil bloquant 70 %).
- Endpoints : `GET /api/v1/ping`, `/actuator/health/{liveness,readiness}` ; `/actuator/env` non exposé (testé).

## Décisions à valider par le Lead Dev

1. ~~**ADR-0002** : Spring Boot 4.2 au lieu de 3~~ : accepté le 2026-12-16 (support OSS jusqu'au 2027-12-31).
2. **C4 conteneurs** : points ouverts (consommateur interne ou séparé, React ou Thymeleaf, outbox).
3. Activer la protection de branche sur `main` (PR + CI verte + 1 revue) dans les réglages GitHub.

## Suite

| Sprint | Ajout prévu dans le dépôt |
|---|---|
| S1 | Indicateurs qualité (L1), board Kanban |
| S3 | Bacs à sable k3d/cert-manager, Keycloak, RabbitMQ dans `infra/` ; C4 finalisé |
| S4 | Chart Helm, SonarQube dans la CI |
| S5 | Trivy, Gitleaks, ZAP ; US1-US2 ; Testcontainers |
| S6 | US3, Cucumber, observabilité, déploiement continu |
