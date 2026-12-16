# Backlog et board Kanban

- **Source de vérité** : [`backlog.csv`](backlog.csv) (3 user stories, 32 tâches), repris du
  doc de gestion de projet. Toute nouvelle tâche s'ajoute ici, en PR.
- **Sur GitHub** : une issue par ligne (`Txx - …`, `USx - …`), un jalon par sprint (S1 à S8,
  échéance = dernier jour du sprint), des labels `niveau:N1|N2|N3|H`, `phase:*`, `agent:*`,
  `story` / `task`. Ils sont créés par
  [`scripts/backlog/seed_github.py`](../../scripts/backlog/seed_github.py), idempotent :

  ```bash
  python3 scripts/backlog/seed_github.py --repo StormforgedOnStake/petite-maison-epouvante --dry-run
  python3 scripts/backlog/seed_github.py --repo StormforgedOnStake/petite-maison-epouvante
  ```

## Board Kanban (GitHub Projects)

Le board est un projet GitHub relié au dépôt. Sa création passe par l'interface (l'API des
Projects n'est que GraphQL) :

1. Dépôt → onglet **Projects** → **Link a project** → **New project** → modèle **Board**,
   nom « PME — Backlog V1 ».
2. Colonnes (champ *Status*) : `Backlog`, `Sprint en cours`, `En cours`, `En revue`, `Terminé`.
3. **Workflows** du projet : activer *Auto-add to project* avec le filtre
   `is:issue repo:StormforgedOnStake/petite-maison-epouvante`, *Item closed → Terminé*,
   *Pull request merged → Terminé*.
4. Ajouter les issues existantes : barre de saisie du board → `#` → sélectionner les issues
   (ou *Add items from repository* avec le même filtre).
5. Vue complémentaire **Table** groupée par *Milestone* pour la planification de sprint.

## Flux d'une carte

| Colonne | Entrée | Sortie |
|---|---|---|
| Backlog | Issue créée depuis `backlog.csv` | Planification du lundi (Definition of Ready remplie) |
| Sprint en cours | Jalon du sprint actif | Branche ouverte par l'orchestrateur ou le Lead Dev |
| En cours | Branche `type/Txx-…` | PR ouverte avec `Closes #n` |
| En revue | PR ouverte, CI en cours | Revue selon le niveau (N1 / N2 / N3) |
| Terminé | PR fusionnée (Definition of Done) | — |
