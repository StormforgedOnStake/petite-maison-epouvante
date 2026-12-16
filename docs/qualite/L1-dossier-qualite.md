# L1 — Dossier qualité : 4 indicateurs ISO 25010

- **Tâche** : T03 — niveau N3 (score 6/8 : incertitude 1, composants 2, sécurité 1, coût d'erreur 2)
- **Compétence évaluée** : C1 « Évaluer la qualité du développement »
- **Décision associée** : [ADR-0009](../adr/0009-indicateurs-qualite.md)
- **Statut** : proposé ; second avis N3 contradicteur rendu le 2026-12-16 (11 objections
  traitées, voir §6) ; en attente du gate Lead Dev

## 1. Pourquoi 4 indicateurs, et pourquoi ceux-là

La dette technique, c'est tout ce qui rend le prochain changement plus cher que nécessaire.
Elle s'accumule quand elle est **invisible** et **sans seuil**. Le projet retient donc une
règle : **chaque indicateur est mesuré par un outil, à chaque pipeline, avec un seuil
chiffré ; un seuil franchi fait échouer un contrôle requis pour fusionner** (ou, pour la
charge, bloque le passage du jalon J4).

Référentiel : modèle de qualité produit [ISO/IEC 25010:2023](https://www.iso.org/standard/78176.html)
pour les caractéristiques, ISO/IEC 25023 pour les mesures (par exemple la mesure
*test coverage* rattachée à la fiabilité). Les 4 indicateurs couvrent **3 caractéristiques
principales** : la maintenabilité reçoit deux indicateurs parce que c'est là que se loge la
dette de code (I1, I2), puis la sécurité (I3) et l'efficacité de performance (I4). La
fiabilité est couverte en secondaire (I1 : *faultlessness* ; I4 : taux d'erreur).

| # | Indicateur | ISO/IEC 25010:2023 | Type de dette visé | Outil | Seuil | Effet | Outillé |
|---|---|---|---|---|---|---|---|
| I1 | Couverture de tests | Maintenabilité → testabilité ; Fiabilité → *faultlessness* | Dette de test | JaCoCo ; SonarQube sur le nouveau code | Lignes ≥ 70 % global (JaCoCo) ; *Coverage* Sonar (lignes + conditions) ≥ 80 % sur le nouveau code | Contrôle CI requis | **Oui (S0)** pour JaCoCo, S4 pour Sonar |
| I2 | Dette SQALE + duplication | Maintenabilité → analysabilité, modularité, modifiabilité | Dette de code et de conception | SonarQube | Note de maintenabilité A (ratio ≤ 5 %) et duplication ≤ 3 % sur le nouveau code | Contrôle CI requis (voir §3, analyse de PR) | S4 (T15) |
| I3 | Vulnérabilités et secrets | Sécurité → confidentialité, intégrité, résistance | Dette de dépendances / sécurité | Trivy, Gitleaks, OWASP ZAP baseline | 0 CRITICAL et 0 HIGH (Trivy) hors dérogation datée ; 0 secret ; 0 alerte ZAP de risque High | Contrôle CI requis | S5 (T16) |
| I4 | p95 et taux d'erreur sous charge | Efficacité de performance → comportement temporel, capacité ; Fiabilité → *faultlessness* | Dette de performance / architecture | JMeter (gate) ; Prometheus / Grafana (suivi) | p95 < 500 ms et erreurs < 1 % à 100 utilisateurs simultanés sur `GET /annonces` | Gate du jalon J4 | S6-S7 (T23, T25) |

### Pourquoi pas d'indicateur d'accessibilité

Le projet impose les bonnes pratiques RGAA (ISO 25010:2023 : capacité d'interaction →
inclusivité). Elles ne sont pas un 5ᵉ indicateur : la V1 n'a qu'un écran, et l'outillage
automatisé (axe, Pa11y) est hors stack, donc soumis à ADR. L'accessibilité est vérifiée par
une grille RGAA en recette de l'écran POC (T22) et réévaluée en V2.

## 2. Fiche par indicateur

### I1 — Couverture de tests

- **Définition** : JaCoCo, lignes exécutées par les tests ÷ lignes exécutables de
  `troc-service`. SonarQube (à partir de S4), métrique *Coverage* qui combine lignes et
  conditions, calculée sur le seul nouveau code de la PR.
- **Mesure** : agent JaCoCo pendant `./mvnw verify` ; règle `check` au niveau `BUNDLE`
  ([`pom.xml`](../../services/troc-service/pom.xml), propriété `coverage.minimum`).
- **Seuil** : 70 % global, objectif mesurable fixé dans le cadrage du projet. 80 % sur le
  nouveau code (valeur de la gate Sonar way) : le code neuf ne doit pas faire baisser la moyenne.
- **Lien avec la dette** : un code non testé ne peut pas être refactoré sans risque ; il se
  fige et la dette s'y concentre. Le seuil force à tester au fil de l'eau.
- **Limite** : la couverture mesure ce qui est exécuté, pas ce qui est vérifié. Parade :
  revue des assertions en PR, tests d'acceptation issus des critères Gherkin (T21) ; le
  *mutation testing* (PIT) est noté pour la remédiation, non retenu en V1 (coût de build).
- **Valeur de départ** : 81,8 % sur 11 lignes (S0), non représentative.

### I2 — Dette SQALE et duplication

- **Définition** : ratio de dette = temps estimé de correction des problèmes de
  maintenabilité ÷ coût estimé d'écriture du code (modèle SQALE de SonarQube). Note A = ratio
  ≤ 5 %. Duplication = lignes dupliquées ÷ lignes, métrique distincte de la note.
- **Seuil** : note A et duplication ≤ 3 % sur le nouveau code. Si la gate « Sonar way » de
  la version retenue ne contient plus la note de maintenabilité, une gate « PME » dérivée
  l'ajoute (à vérifier en T15).
- **Lien avec la dette** : c'est la mesure directe de la dette de code, chiffrée en minutes.
  Toute dette ajoutée est **visible** dans la PR ; elle est **bloquée** au-delà de 5 % du
  coût du nouveau code.
- **Limite** : SQALE ne voit que la dette locale. La dette d'architecture (couplage, choix
  techniques) est suivie par les ADR et la revue N3.

### I3 — Vulnérabilités et secrets

- **Définition et seuil, par outil** (chaque outil a sa propre échelle) :
  - **Trivy** (dépendances Maven + image) : sévérité fournie par Trivy, 0 CRITICAL et 0 HIGH,
    `--exit-code 1`. Seule exception : une dérogation dans `.trivyignore.yaml` (CVE, raison,
    `expired_at` à 7 jours au plus), ajoutée par PR relue par le Lead Dev ; à expiration, le
    contrôle redevient rouge sans intervention.
  - **Gitleaks** : 0 secret. Commits de la PR à chaque exécution, historique complet en job planifié.
  - **OWASP ZAP baseline** : 0 alerte de risque High (règles `FAIL` dans `.zap/rules.tsv`),
    joué sur l'application démarrée dans le job.
  - Risques moyens et bas : traités à l'audit (T27).
- **Lien avec la dette** : les dépendances obsolètes sont la dette de sécurité la plus
  fréquente, et elle grossit sans aucun commit. Le scan continu et Dependabot la rendent visible
  chaque semaine ; la dérogation qui expire empêche de la repousser indéfiniment.
- **Limite** : un scanner ne trouve que ce qu'il connaît (CVE publiées, règles passives).
  L'audit OWASP Top 10 / STRIDE (T27) complète.

### I4 — Performance sous charge

- **Hypothèse de charge** (à confirmer en T25) : quelques milliers de membres actifs, pic
  événementiel (festival, sortie du fanzine) à environ 5 % connectés en même temps, soit
  100 utilisateurs virtuels avec un temps de réflexion de 3 s, environ 30 requêtes/s.
- **Définition** : p95 du temps de réponse mesuré **côté client par JMeter**, et taux
  d'erreur (5xx + dépassement d'un délai de 2 s), sur la consultation des annonces, 10 min de
  palier après 2 min de montée en charge.
- **Seuil** : p95 < 500 ms (cible interne d'une consultation perçue comme fluide) et
  erreurs < 1 %.
- **Mesure automatisée** : job `workflow_dispatch` qui lance JMeter en mode non graphique
  (`-n -e -o`), lit `statistics.json` (`Total.pct2ResTime` = p95 avec la configuration par
  défaut, `Total.errorPct`) et échoue si un seuil est franchi ; le rapport archivé est la
  preuve du jalon J4. Pas de campagne par PR : trop lente et trop bruitée sur des runners partagés.
- **Suivi continu** : histogrammes Micrometer `http.server.requests`
  (`percentiles-histogram` activé) dans Grafana ; c'est un p95 **côté serveur**, plus bas que
  celui de JMeter, utilisé pour l'alerte et non pour la gate.
- **Lien avec la dette** : une régression de performance détectée tôt coûte une correction
  ciblée (index, pagination, cache) ; découverte en production, elle coûte une refonte.
- **Limite** : un cluster local ne reproduit pas la production ; la valeur sert de référence
  de régression entre deux versions, pas de promesse de capacité.

## 3. Comment le blocage est réellement obtenu

Une CI rouge n'empêche pas à elle seule une fusion. Le blocage repose sur :

1. **Le ruleset GitHub de `main`** : fusion uniquement par PR, contrôles requis
   `Build, tests et couverture (troc-service)` et `Build de l'image Docker`, puis la gate
   Sonar et les scans dès S4-S5 ; pas de contournement administrateur. Le dépôt est public,
   les rulesets sont donc disponibles sur le plan gratuit. Une capture du ruleset est jointe
   au dossier de soutenance.
2. **L'analyse SonarQube des PR** : SonarQube Community n'analyse que la branche
   principale ; il ne peut pas bloquer une PR. Le choix (SonarQube Cloud, gratuit pour un
   dépôt public, ou contrôle après fusion avec tâche corrective) est tranché par ADR en T15.
   La CI attend le verdict avec `-Dsonar.qualitygate.wait=true`, sinon le job resterait vert.

## 4. Où les indicateurs apparaissent

| Lieu | I1 | I2 | I3 | I4 |
|---|---|---|---|---|
| Contrôle requis de la PR | `verify` échoue sous 70 % | Gate Sonar (S4) | Jobs de scan (S5) | — |
| Résumé « Indicateurs qualité » de chaque exécution CI | Valeur mesurée | Statut | Statut | Statut |
| Grafana | — | — | — | Tableau de bord (S6) |
| [Journal des indicateurs](journal-indicateurs.md) | Relevé chaque vendredi | idem | idem + dérogations ouvertes | idem |

Le résumé est produit dès maintenant ; les indicateurs pas encore outillés y apparaissent
comme « prévu Sx », ce qui rend visible ce qui manque.

## 5. Règles de gestion

1. Baisser un seuil, désactiver un test ou ignorer une vulnérabilité pour faire passer la CI
   est interdit (voir `CLAUDE.md`), sauf dérogation tracée et datée selon I3, relue par le Lead Dev.
2. Relever un seuil est encouragé quand la valeur le dépasse durablement (3 sprints).
3. Un indicateur hors seuil au relevé du vendredi devient une tâche du sprint suivant.
4. Les seuils sont revus au jalon J1 (22 janv.) puis à J4 (26 mars) avec l'audit.

## 6. Second avis N3 (contradicteur) et traitement

| # | Objection | Traitement |
|---|---|---|
| 1 | SonarQube Community ne bloque pas une PR | §3.2 ; choix par ADR en T15 |
| 2 | « Bloque la fusion » sans règle de protection | §3.1 ; ruleset à activer (point Lead Dev) |
| 3 | I3 non mesurable (CVSS, ZAP sans « critique », dérogations) | §2 I3 réécrit par outil, dérogation qui expire |
| 4 | Correspondance ISO trompeuse (3 caractéristiques, disponibilité) | §1 réécrit, ISO 25023 cité, disponibilité retirée de I4 |
| 5 | Couverture Sonar ≠ couverture JaCoCo | §1 et §2 I1 précisés ; colonne au journal |
| 6 | I2 ne bloque pas toute hausse ; ≤ 3 % | §2 I2 corrigé |
| 7 | Seuils I4 non justifiés, gate manuelle | Hypothèse de charge + job JMeter automatisé |
| 8 | Script CI : faux vert possible | Script durci (seuil introuvable, 0 ligne, locale) |
| 9 | Types de dette, accessibilité | Colonne « type de dette » ; paragraphe RGAA ; option E dans l'ADR |
| 10 | Journal incomplet | Colonnes ajoutées, ligne S0 annotée |
| 11 | ADR imprécis | Seuils dans la décision, option D corrigée |

## 7. Points à vérifier par le Lead Dev (gate N3)

- [ ] Les 4 indicateurs et leurs seuils me conviennent et je sais justifier chacun devant le jury.
- [ ] Le ruleset de `main` est activé avec les contrôles requis (§3.1).
- [ ] L'hypothèse de charge I4 (100 utilisateurs, ~30 req/s) est plausible pour l'enseigne.
- [ ] I4 bloque le jalon J4 et non chaque PR.
