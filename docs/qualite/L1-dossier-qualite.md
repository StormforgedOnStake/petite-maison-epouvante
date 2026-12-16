# L1 — Dossier qualité : 4 indicateurs ISO 25010

- **Tâche** : T03 — niveau N3 (score 6/8 : incertitude 1, composants 2, sécurité 1, coût d'erreur 2)
- **Compétence évaluée** : C1 « Évaluer la qualité du développement »
- **Décision associée** : [ADR-0009](../adr/0009-indicateurs-qualite.md)
- **Statut** : proposé, en attente du gate Lead Dev

## 1. Pourquoi 4 indicateurs, et pourquoi ceux-là

La dette technique, c'est tout ce qui rend le prochain changement plus cher que nécessaire :
code non testé qu'on n'ose plus toucher, code dupliqué ou trop complexe, dépendances
vulnérables qu'on repousse, lenteurs découvertes en production. Elle s'accumule quand elle est
**invisible** et **sans seuil**.

Le projet retient donc une règle simple : **chaque indicateur est mesuré par un outil, à
chaque pipeline, avec un seuil chiffré ; un seuil franchi bloque la fusion** (ou, pour la
charge, bloque le passage du jalon). Les 4 indicateurs couvrent les 4 caractéristiques
d'[ISO/IEC 25010:2023](https://www.iso.org/standard/78176.html) les plus exposées pour une
plateforme commerciale communautaire : maintenabilité, sécurité, efficacité de performance
et fiabilité.

| # | Indicateur | ISO/IEC 25010:2023 (caractéristique → sous-caractéristiques) | Outil | Seuil | Bloquant | Disponible |
|---|---|---|---|---|---|---|
| I1 | Couverture de lignes par les tests | Maintenabilité → testabilité, modifiabilité ; Fiabilité → absence de défauts (*faultlessness*) | JaCoCo (puis SonarQube sur le nouveau code) | ≥ 70 % global, ≥ 80 % sur le nouveau code | Oui, `./mvnw verify` échoue | **Oui (S0)** |
| I2 | Ratio de dette technique (SQALE) + duplication | Maintenabilité → analysabilité, modularité, modifiabilité | SonarQube | Note A (ratio ≤ 5 %) et duplication < 3 % sur le nouveau code | Oui, quality gate Sonar | S4 (T15) |
| I3 | Vulnérabilités critiques / hautes ouvertes | Sécurité → confidentialité, intégrité, résistance | Trivy (SCA + image), Gitleaks (secrets), OWASP ZAP baseline (DAST) | 0 critique, 0 secret ; hautes : correctif ou dérogation datée sous 7 jours | Oui pour critique et secret | S5 (T16) |
| I4 | Temps de réponse p95 et taux d'erreur sous charge | Efficacité de performance → comportement temporel, capacité ; Fiabilité → disponibilité | JMeter (campagne), Prometheus / Grafana (suivi continu) | p95 < 500 ms et erreurs < 1 % à 100 utilisateurs simultanés sur `GET /annonces` | Gate du jalon J4, alerte Grafana ensuite | S6-S7 (T23, T25) |

Les sous-caractéristiques suivent l'édition 2023 de la norme, qui remplace l'édition 2011 :
*maturity* y devient *faultlessness* et la sécurité gagne *resistance* (résistance aux attaques).

## 2. Fiche par indicateur

### I1 — Couverture de tests

- **Définition** : lignes exécutées par les tests ÷ lignes exécutables du service `troc-service`.
- **Mesure** : agent JaCoCo pendant `./mvnw verify` ; règle `check` au niveau `BUNDLE`
  ([`pom.xml`](../../services/troc-service/pom.xml), propriété `coverage.minimum`).
- **Seuil** : 70 % global (exigence du sujet). À partir de S4, SonarQube applique en plus
  80 % sur le **nouveau code** (valeur par défaut de la gate « Sonar way ») : on ne fait pas
  baisser la moyenne avec du code neuf non testé.
- **Lien avec la dette** : un code non testé ne peut pas être refactoré sans risque ; il se
  fige et la dette s'y concentre. Le seuil force à tester au fil de l'eau, pas « à la fin ».
- **Limite connue** : la couverture mesure ce qui est exécuté, pas ce qui est vérifié. Parade :
  revue des assertions en PR, tests d'acceptation issus des critères Gherkin (T21) ; option
  PIT (mutation testing) notée pour la remédiation, non retenue en V1 (coût de build).
- **Valeur de départ** : 81,8 % (sprint 0, 4 tests).

### I2 — Dette technique SQALE et duplication

- **Définition** : ratio de dette = temps estimé de correction des *code smells* ÷ coût
  estimé de réécriture du code (modèle SQALE de SonarQube). Note A = ratio ≤ 5 %.
  Duplication = lignes dupliquées ÷ lignes totales.
- **Mesure** : analyse SonarQube dans la CI (T15, S4), avec import du rapport JaCoCo.
- **Seuil** : note de maintenabilité A et duplication < 3 % sur le nouveau code.
- **Lien avec la dette** : c'est la mesure directe de la dette, chiffrée en minutes à chaque
  commit ; une hausse est visible dans la PR et bloquée avant fusion.
- **Limite connue** : le modèle SQALE ne voit que la dette « locale » (code) ; la dette
  d'architecture (couplage entre services, choix techniques) est suivie par les ADR et la
  revue N3.

### I3 — Vulnérabilités ouvertes

- **Définition** : nombre de vulnérabilités de sévérité CRITICAL et HIGH (CVSS ≥ 7,0) non
  traitées, toutes sources confondues : dépendances Maven et image (Trivy), secrets dans
  l'historique Git (Gitleaks), alertes du scan dynamique sur l'application déployée (ZAP).
- **Seuil** :
  - 0 critique et 0 secret : **bloquant** en PR ;
  - haute : la PR passe, mais une issue `sec` est ouverte et doit être corrigée ou justifiée
    (dérogation écrite, datée, dans `.trivyignore` avec la raison) **sous 7 jours** ;
  - moyennes et basses : revues lors de l'audit (T27).
- **Lien avec la dette** : les dépendances obsolètes sont la dette de sécurité la plus
  fréquente ; elle grossit seule, sans aucun commit. Le scan continu et Dependabot la rendent
  visible chaque semaine.
- **Limite connue** : un scanner ne trouve que ce qu'il connaît (CVE publiées, règles ZAP
  passives). L'audit OWASP Top 10 / STRIDE (T27) complète.

### I4 — Performance sous charge

- **Définition** : 95ᵉ centile du temps de réponse et taux de réponses en erreur (5xx et
  timeouts) sur la consultation des annonces, 100 utilisateurs virtuels simultanés, 10 min
  de palier après 2 min de montée en charge.
- **Mesure** : scénario JMeter (T25) joué sur le cluster k3d ; en continu, histogrammes
  Micrometer `http.server.requests` lus dans Grafana (T23).
- **Seuil** : p95 < 500 ms et erreurs < 1 %. Bloquant pour le **jalon J4**, pas pour chaque
  PR (une campagne de charge par PR serait trop lente et trop bruitée sur des runners partagés).
- **Lien avec la dette** : une régression de performance détectée tôt coûte une correction
  ciblée (index, pagination, cache) ; découverte en production, elle coûte une refonte.
- **Limite connue** : un cluster local ne reproduit pas la production ; la valeur sert de
  **référence de régression** entre deux versions, pas de promesse de capacité.

## 3. Où les indicateurs apparaissent

| Lieu | I1 | I2 | I3 | I4 |
|---|---|---|---|---|
| Pipeline (PR) | Échec de `verify` + résumé du job | Quality gate Sonar (S4) | Échec des jobs de scan (S5) | — |
| Résumé « Indicateurs qualité » de chaque exécution CI | Valeur mesurée | Statut | Statut | Statut |
| Grafana | — | — | — | Tableau de bord (S6) |
| [Journal des indicateurs](journal-indicateurs.md) | Relevé chaque vendredi en revue de sprint | idem | idem | idem |

Le résumé « Indicateurs qualité » est produit dès maintenant par la CI : les indicateurs pas
encore outillés y apparaissent comme « prévu Sx », ce qui rend visible ce qui manque.

## 4. Règles de gestion

1. Baisser un seuil, désactiver un test ou ignorer une vulnérabilité pour faire passer la CI
   est interdit (voir `CLAUDE.md`) ; toute dérogation passe par une PR relue par le Lead Dev.
2. Relever un seuil est encouragé quand la valeur mesurée le dépasse durablement (3 sprints).
3. Un indicateur hors seuil au relevé du vendredi devient une tâche du sprint suivant.
4. Les seuils sont revus au jalon J1 (22 janv.) puis à J4 (26 mars) avec l'audit.

## 5. Points à vérifier par le Lead Dev (gate N3)

- [ ] Les 4 indicateurs et leurs seuils me conviennent et je sais justifier chacun devant le jury.
- [ ] Le seuil I1 « nouveau code ≥ 80 % » (en plus des 70 % globaux) est accepté.
- [ ] La règle I3 « hautes sous 7 jours, non bloquantes en PR » est acceptée.
- [ ] I4 bloque le jalon J4 et non chaque PR.
