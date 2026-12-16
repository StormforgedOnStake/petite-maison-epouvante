# Sprint 1 — Cadrage, dépôt, indicateurs qualité

Sprint planifié du 4 au 8 janvier 2027, réalisé par anticipation le 16 décembre 2026.
Tâches : T01, T02, T03 (jalons GitHub [S1](https://github.com/StormforgedOnStake/petite-maison-epouvante/milestone/1)).

## Périmètre réalisé

| Tâche | Livrable | Fichiers |
|---|---|---|
| T01 Cadrage V1 | Note de cadrage, 12 hypothèses | [`docs/cadrage/T01-cadrage-v1.md`](../cadrage/T01-cadrage-v1.md) |
| T02 Board Kanban (reste du T02 après S0) | Backlog versionné, 35 issues, 8 jalons, 19 labels, procédure du board | [`docs/backlog/`](../backlog/README.md), [`scripts/backlog/`](../../scripts/backlog/seed_github.py) |
| T03 Indicateurs qualité | L1 Dossier qualité, ADR-0009, journal, tableau des indicateurs dans la CI | [`docs/qualite/`](../qualite/L1-dossier-qualite.md), [ADR-0009](../adr/0009-indicateurs-qualite.md), `.github/workflows/ci.yml` |

## Routage IA appliqué

| Tâche | Score (incert. / compos. / sécu / coût) | Niveau | Réalisé par | Contrôle |
|---|---|---|---|---|
| T01 | — | H | orchestrateur (préparation) | Décision Lead Dev |
| T02 | 0/1/0/1 = 2 | N1 | orchestrateur (rôle agent-devops) | Relecture orchestrateur + CI |
| T03 | 1/2/1/2 = 6 | N3 | orchestrateur (Opus) | Second avis agent-qualité N3 contradicteur : 11 objections, toutes traitées ([L1 §6](../qualite/L1-dossier-qualite.md#6-second-avis-n3-contradicteur-et-traitement)) → **gate Lead Dev** |

Le second avis a trouvé trois défauts bloquants qu'une relecture simple aurait laissés
passer : la gate SonarQube Community ne peut pas bloquer une PR, « bloque la fusion »
n'était adossé à aucune règle de protection, et le seuil I3 n'était pas mesurable par les
outils cités. C'est l'argument concret pour le contrôle N3 en soutenance.

## Mesures (journal)

- I1 couverture : 81,8 % (inchangé, aucun code Java modifié dans ce sprint).
- I2-I4 : non outillés, affichés « prévu Sx » dans le résumé de la CI.

## Décisions à prendre par le Lead Dev

1. **Gate N3 du dossier qualité** : valider les 4 indicateurs et seuils (L1 §7), puis passer
   l'ADR-0009 à « Accepté ».
2. **Hypothèses T01** H4 à H10 : valider ou corriger.
3. **Protection de `main`** : l'API GitHub indique qu'aucune règle n'est active. Créer un
   ruleset (Settings → Rules → Rulesets) : PR obligatoire, contrôles requis
   `Build, tests et couverture (troc-service)` et `Build de l'image Docker`.
4. **Board Kanban** : créer le projet GitHub (5 minutes, [procédure](../backlog/README.md#board-kanban-github-projects)).
5. **PR Dependabot** qui passe le JRE de 21 à 24 : à fermer (contraire à l'ADR-0002) ;
   Dependabot ne la reproposera plus.

## Suivi des décisions (2026-12-16)

1. Dossier qualité : validé, PR #39 fusionnée.
2. Hypothèses T01 : validées après contrôle de conformité aux consignes ; T01 fermée.
3. Ruleset de `main` : actif (PR obligatoire, 2 checks requis, aucun contournement).
4. Board Kanban : créé, 33 issues ouvertes ajoutées.
5. PR Dependabot Temurin 24 : fermée ; PR Maven 3.10.3 fusionnée.

## Suite (S2)

T04 cycle DevSecOps, T05 schéma CI/CD, T06 compétences et formation, T07 exigences,
T08 user stories Gherkin ; jalon J1 le 22 janvier.
