# ADR-0008 : GitHub Actions et flux trunk-based

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T02, T15

## Contexte

Le dépôt est sur GitHub ; la chaîne doit porter tests, quality gates et scans de sécurité,
et être lisible par le jury.

## Décision

GitHub Actions, un workflow `ci.yml` sur chaque PR et sur `main`. Flux trunk-based : branches
courtes, squash merge, `main` protégée (CI verte + revue). Jobs ajoutés par sprint :

| Sprint | Ajout |
|---|---|
| S0 | Build Maven, tests, couverture JaCoCo ≥ 70 % bloquante, build de l'image Docker |
| S4 | SonarQube (quality gate) |
| S5 | Trivy (dépendances + image), Gitleaks, OWASP ZAP baseline |
| S6 | Publication de l'image, déploiement Helm |

## Conséquences

- Pipeline versionné avec le code, sans serveur CI à maintenir.
- Actions épinglées en version majeure, mises à jour par Dependabot.
