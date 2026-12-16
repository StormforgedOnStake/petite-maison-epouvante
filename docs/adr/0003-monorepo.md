# ADR-0003 : Un monorepo unique

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T02

## Contexte

Un seul développeur humain, un service métier en V1, de la documentation évaluée (livrables
L1-L11), de l'infrastructure (K8s, Helm) et un pipeline. Les sous-agents doivent voir la
cohérence code / docs / infra d'un coup d'œil.

## Décision

Un dépôt unique : `services/` (un dossier par service), `infra/`, `docs/`, `.github/`, `.claude/`.
La CI filtre par chemin (`paths`) pour ne construire que ce qui change.

## Conséquences

- Une PR peut livrer code + manifeste + doc d'une même tâche ; revue simple.
- Si la plateforme grossit (vente, liseuse…), chaque service garde son dossier et son job CI ;
  un découpage en plusieurs dépôts reste possible plus tard.
