# ADR-0001 : Enregistrer les décisions d'architecture sous forme d'ADR

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T02

## Contexte

Le projet est conduit par un Lead Dev assisté d'un orchestrateur IA et de sous-agents. Les
choix doivent rester traçables, relus et explicables en soutenance, et un sous-agent doit
pouvoir retrouver une décision sans reposer la question.

## Décision

Chaque décision structurante est écrite dans `docs/adr/NNNN-titre.md` (format de Michael
Nygard, modèle `0000-modele.md`), relue en PR, et acceptée par le Lead Dev.

## Conséquences

- Historique versionné avec le code, cité dans les livrables L6 et L7.
- Un ADR n'est jamais réécrit : on le remplace par un nouveau qui le référence.
