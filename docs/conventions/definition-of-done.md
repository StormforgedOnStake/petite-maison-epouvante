# Definition of Done

Une tâche ou une user story est **Terminée** quand :

1. La CI est verte sur la PR (build, tests, couverture ≥ 70 %, image Docker construite ;
   puis SonarQube, Trivy, Gitleaks, ZAP dès leur ajout en S4-S5).
2. La quality gate est passée (aucun indicateur hors seuil).
3. La revue correspond au niveau de complexité (N1 / N2 / N3, voir `CLAUDE.md`).
4. Les critères d'acceptation (Gherkin pour les stories) sont couverts par des tests automatisés.
5. La documentation touchée est à jour (README, ADR, C4).
6. Le Lead Dev est capable d'expliquer le changement sans support.

## Definition of Ready

Une tâche entre dans un sprint quand elle a : un livrable identifié (L1-L11), un score de
complexité et un niveau, un sous-agent assigné, des critères d'acceptation vérifiables.
