# ADR-0009 : Piloter la qualité par 4 indicateurs à seuil bloquant

- **Statut** : Proposé
- **Date** : 2026-12-16
- **Décideur** : Lead Dev (gate N3) ; rédigé par : orchestrateur ; second avis : agent-qualité N3, 2026-12-16, objections traitées dans le [dossier L1 §6](../qualite/L1-dossier-qualite.md#6-second-avis-n3-contradicteur-et-traitement)
- **Tâche** : T03

## Contexte

Le sujet demande 4 indicateurs qualité (ISO 25010) justifiés au regard de la dette technique.
Le développement est en grande partie produit par des agents IA : sans garde-fou automatique,
le volume de code peut croître plus vite que la capacité de relecture du Lead Dev. Les
indicateurs doivent donc être mesurés par des outils, à chaque pipeline, et pas relevés à la main.

## Décision

Quatre indicateurs, détaillés dans le [dossier qualité L1](../qualite/L1-dossier-qualite.md) :
couverture de tests (I1), dette SQALE et duplication (I2), vulnérabilités critiques / hautes
(I3), p95 et taux d'erreur sous charge (I4). I1 à I3 font échouer un contrôle requis par le
ruleset de `main` ; I4 bloque le passage du jalon J4. Chaque exécution CI publie un résumé
des 4 indicateurs.

Seuils : I1 ≥ 70 % de lignes (JaCoCo, global) et ≥ 80 % sur le nouveau code (Sonar) ;
I2 note A (dette ≤ 5 %) et duplication ≤ 3 % sur le nouveau code ; I3 0 CRITICAL / HIGH
Trivy hors dérogation de 7 jours au plus, 0 secret, 0 alerte ZAP High ; I4 p95 < 500 ms et
erreurs < 1 % à 100 utilisateurs simultanés (mesure JMeter).

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| A. 4 indicateurs outillés et bloquants (retenue) | Dette visible à chaque PR, rien à relever à la main, défendable devant un jury | Outillage à mettre en place progressivement (S4-S7) |
| B. Indicateurs relevés en revue de sprint seulement | Simple, aucun outillage | La dette entre dans `main` avant d'être vue ; dépend de la discipline |
| C. Indicateurs de processus (lead time, taux d'échec des déploiements, DORA) | Mesure la chaîne de livraison | Hors du modèle produit ISO 25010 demandé ; peu de données sur un POC de 3 mois |
| D. Complexité cyclomatique à la place de la dette SQALE | Mesure simple et connue | Partielle : la complexité n'est qu'une des règles de la note de maintenabilité (S3776), alors que la note agrège toutes ces règles |
| E. Indicateur d'accessibilité (capacité d'interaction → inclusivité) | Contrainte RGAA | Un seul écran en V1 ; outillage automatisé hors stack (ADR requis) ; couvert par une grille RGAA en recette (T22), réévalué en V2 |

## Conséquences

- Positives : une hausse de dette ou une vulnérabilité critique ne peut plus entrer dans `main`
  sans décision explicite ; le jury voit les valeurs dans l'historique de la CI.
- Négatives : un seuil trop strict peut ralentir le POC ; I4 n'est mesuré qu'à partir de S6.
- Dépendances : le blocage exige un ruleset sur `main` et une analyse Sonar des PR
  (SonarQube Community ne le permet pas, choix par ADR en T15).
- À surveiller : nombre de dérogations I3 ouvertes (cible 0 au jalon J4), stabilité des
  mesures de charge entre deux campagnes.
