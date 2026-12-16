# L3 — Pipeline CI/CD cible

- **Tâche** : T05 (issue #11) — niveau N2 (score 4/8 : incertitude 1, composants 1, sécurité 1, coût d'erreur 1)
- **Compétences évaluées** : C2 « Politique de tests », C4 « Chaîne de livraison continue »
- **Décisions associées** : [ADR-0008](../adr/0008-ci-github-actions.md), [ADR-0009](../adr/0009-indicateurs-qualite.md), [ADR-0007](../adr/0007-kubernetes-helm.md)
- **Statut** : proposé, revue N2 (CI verte, revue orchestrateur, lecture du diff par le Lead Dev)

Ce document décrit le pipeline **cible**. Il distingue ce qui est **en place** (fichier cité)
de ce qui est **prévu** (sprint et tâche). Les mesures de sécurité par étape sont dans
[L2 — cycle DevSecOps](../securite/L2-cycle-devsecops.md). Les indicateurs I1 à I4 et leurs
seuils sont définis dans [L1](../qualite/L1-dossier-qualite.md).

## 1. Schéma du pipeline cible

Légende : rectangle = job, losange = gate bloquante, cylindre = artefact. Les jobs en
pointillés sont **prévus**. Seuls J1 et J6 (build) existent dans
[`ci.yml`](../../.github/workflows/ci.yml).

```mermaid
flowchart LR
  subgraph TRG["Déclencheurs"]
    T1["pull_request vers main"]
    T2["push sur main"]
    T3["tag v*.*.* (prévu)"]
    T4["workflow_dispatch"]
    T5["schedule hebdo (prévu)"]
  end

  T1 --> J1
  T1 --> J4
  T1 --> J5
  T1 --> J6
  T2 --> J1
  T4 --> J1
  T4 --> JM
  T5 --> J4H

  J1["J1 Build + tests unitaires<br/>JaCoCo (en place)"] --> G1{"I1 couverture<br/>≥ 70 %"}
  J1 --> A1[("rapports surefire<br/>+ JaCoCo")]
  G1 --> J2["J2 Tests d'intégration<br/>Testcontainers (S5, T20)"]
  G1 --> J3["J3 SonarQube<br/>(S4, T15)"]
  G1 --> J7["J7 Acceptation<br/>Cucumber + RestAssured (S6, T21)"]
  A1 --> J3
  J2 --> G2{"Tests verts"}
  J3 --> G3{"Quality gate<br/>I1 ≥ 80 % neuf, I2 A, dup ≤ 3 %"}
  J7 --> G7{"Scénarios verts"}

  J4["J4 Gitleaks (S5, T16)"] --> G4{"0 secret"}
  J5["J5 Trivy fs / SCA (S5, T16)"] --> G5{"0 CRITICAL / HIGH"}
  J4H["J4 bis Gitleaks historique complet"] --> G4

  J6["J6 Build image (en place)<br/>+ scan Trivy image (S5, T16)"] --> I1[("image pme/troc-service:sha")]
  J6 --> G6{"0 CRITICAL / HIGH<br/>image"}

  I1 --> J8["J8 Déploiement Helm sur k3d<br/>éphémère (S6, T24)"]
  G2 --> J8
  J8 --> A2[("chart Helm<br/>infra/helm")]
  J8 --> J9["J9 ZAP baseline<br/>sur l'application déployée (S5-S6, T16)"]
  J9 --> G9{"0 alerte High"}

  G1 & G2 & G3 & G4 & G5 & G6 & G7 & G9 --> MRG{"Contrôles requis verts<br/>fusion autorisée"}
  MRG --> PUB["Publication image + chart<br/>(S6, sur push main)"]
  T3 --> PUB
  PUB --> REL[("image versionnée<br/>+ chart packagé")]

  JM["JMeter, hors PR<br/>(S7, T25)"] --> G10{"I4 p95 < 500 ms<br/>erreurs < 1 %"}
  JM --> A3[("rapport statistics.json")]

  classDef prevu stroke-dasharray: 5 5
  class J2,J3,J4H,J7,J8,J9,J4,J5,JM,PUB prevu
```

Choix de parallélisme, justifiés :

- J4 (Gitleaks), J5 (Trivy fs) et J6 (build image) ne dépendent pas des tests : ils partent
  **en parallèle de J1** pour tenir le budget de temps. Aujourd'hui `docker-image` a
  `needs: build-test` ; le retirer est un choix à valider en S6 (voir §8).
- J3 réutilise le rapport JaCoCo de J1 (artefact) au lieu de relancer les tests.
- J7 et J2 démarrent leurs conteneurs eux-mêmes (Testcontainers) : pas besoin de cluster.
- J8 et J9 partagent le même runner : le cluster k3d éphémère n'existe que le temps du job.
- JMeter est hors PR : trop lent et trop bruité sur des runners partagés ([L1 §2 I4](../qualite/L1-dossier-qualite.md)).

## 2. Flux développeur, PR, fusion, livraison

```mermaid
sequenceDiagram
  actor Dev as Développeur ou agent IA
  participant GH as GitHub (PR + ruleset main)
  participant CI as GitHub Actions
  participant Lead as Lead Dev
  participant REG as Registre d'images
  participant K as k3d local

  Dev->>GH: push branche courte (feat/, infra/...) puis PR
  GH->>CI: pull_request
  CI-->>GH: contrôles requis (J1, J6, puis J3 à J9)
  CI-->>GH: résumé "Indicateurs qualité" (I1-I4)
  Lead->>GH: lecture du diff selon le niveau N1/N2/N3
  GH->>GH: fusion squash si tous les contrôles requis sont verts
  GH->>CI: push sur main
  CI->>REG: publie l'image taguée par SHA (S6)
  Dev->>CI: tag vX.Y.Z (prévu) ou workflow_dispatch
  CI->>REG: image versionnée + chart Helm
  Lead->>K: helm upgrade --install (démo, cluster k3d uniquement)
  K-->>Lead: probes readiness OK, HTTPS via Traefik (ADR-0010)
```

Le déploiement en cluster managé européen n'est pas automatisé en V1 : la consigne n'exige
pas de déploiement en (pré)production. La démo se fait sur k3d.

## 3. Détail par job

Les noms des deux contrôles requis actuels sont ceux de `ci.yml`. Les autres noms sont
**proposés** et seront figés dans le ruleset au sprint indiqué.

| Job | Déclencheur | Outil et version | Type de test | Seuil bloquant | Indicateur | Requis | État |
|---|---|---|---|---|---|---|---|
| J1 `Build, tests et couverture (troc-service)` | PR, push main, dispatch | JDK 21 Temurin, Maven wrapper, JUnit via Spring Boot 4.2.0, JaCoCo 0.8.16 | Unitaire + contexte Spring | Lignes ≥ 70 % (`coverage.minimum` 0.70) | I1 | **Oui** | En place : [`ci.yml`](../../.github/workflows/ci.yml), [`pom.xml`](../../services/troc-service/pom.xml) |
| J2 `Tests d'intégration (Testcontainers)` | PR, push main | Testcontainers (BOM Spring Boot), PostgreSQL, RabbitMQ, profil Maven dédié | Intégration | 0 test en échec | I1 (fiabilité) | Oui (nom proposé) | Prévu S5 (T20) |
| J3 `Analyse SonarQube` | PR, push main | SonarScanner Maven, `-Dsonar.qualitygate.wait=true` ; version à épingler en T15 | Analyse statique (SAST qualité) | Gate : couverture neuf ≥ 80 %, note A, duplication ≤ 3 % | I1, I2 | Oui (nom proposé) | Prévu S4 (T15) |
| J4 `Détection de secrets (Gitleaks)` | PR (commits de la PR), hebdo (historique) | Gitleaks, action épinglée en T16 | Secrets | 0 secret | I3 | Oui (nom proposé) | Prévu S5 (T16) |
| J5 `Analyse des dépendances (Trivy)` | PR, push main | Trivy en mode fs, `--exit-code 1` | SCA | 0 CRITICAL, 0 HIGH hors dérogation 7 j max | I3 | Oui (nom proposé) | Prévu S5 (T16) |
| J6 `Build de l'image Docker` | PR, push main | Buildx, `docker/build-push-action` ; Trivy image à ajouter | Scan d'image (étape à venir) | Build OK ; 0 CRITICAL, 0 HIGH | I3 | **Oui** | Build en place : `ci.yml` ; scan prévu S5 (T16) |
| J7 `Tests d'acceptation (Gherkin)` | PR, push main | Cucumber JVM, RestAssured, Testcontainers | Acceptation (critères US1-US3) | 0 scénario en échec | I1 (qualité des assertions) | Oui (nom proposé) | Prévu S6 (T21) |
| J8 `Déploiement Helm sur k3d` | PR, push main | k3d, Helm, `helm lint`, probes Actuator | Smoke de déploiement | Rollout prêt, readiness verte | Aucun direct (preuve C4) | Oui (nom proposé) | Prévu S6 (T24) |
| J9 `ZAP baseline` | PR, push main | OWASP ZAP baseline, règles `.zap/rules.tsv` | DAST passif | 0 alerte High | I3 | Oui (nom proposé) | Prévu S5-S6 (T16) |
| JMeter `Charge (JMeter)` | `workflow_dispatch` | JMeter mode non graphique, `statistics.json` | Charge | p95 < 500 ms, erreurs < 1 % (100 utilisateurs, `GET /annonces`) | I4 | Non (gate du jalon J4) | Prévu S7 (T25) |
| Dependabot | Hebdomadaire | [`dependabot.yml`](../../.github/dependabot.yml) | Mise à jour des dépendances et actions | Aucun (PR ouvertes) | I3 (indirect) | Non | En place |

Chaque étape ajoutée au workflow documente en commentaire l'indicateur qu'elle alimente,
comme le fait déjà l'étape « Indicateurs qualité » de `ci.yml`.

## 4. Pyramide et politique de tests

| Niveau | Outils | Ce que le test prouve | Quand | Durée visée |
|---|---|---|---|---|
| Unitaire (base, le plus nombreux) | JUnit 5, Mockito, AssertJ | La logique métier est correcte, sans I/O | À chaque PR (J1) | < 1 min |
| Contexte Spring / web | `@SpringBootTest`, MockMvc | Le câblage, la validation et les erreurs HTTP | À chaque PR (J1) | < 1 min |
| Intégration | Testcontainers PostgreSQL et RabbitMQ | Les requêtes SQL, les migrations et la publication de messages (US3) | À chaque PR (J2) | 3 à 5 min |
| Acceptation | Cucumber, RestAssured | Les critères Gherkin de US1, US2, US3 sont respectés de bout en bout | À chaque PR (J7) | 3 à 4 min |
| Déploiement (smoke) | Helm, k3d, probes | Le chart installe l'application et elle devient prête | À chaque PR (J8) | 5 à 8 min |
| Sécurité | Gitleaks, Trivy, ZAP, Sonar | Pas de secret, pas de CVE haute, pas de faille passive | À chaque PR (J3-J6, J9) | 1 à 5 min chacun |
| Charge | JMeter | Le service tient 100 utilisateurs sous 500 ms au p95 | Hors PR, avant jalon J4 | 12 min |

Règles :

- Les tests lents ne remplacent pas les rapides : un défaut se corrige au niveau le plus bas possible.
- Les tests d'intégration sont séparés des unitaires par un profil Maven, pour que J1 reste rapide.
- Un test désactivé ou un seuil baissé pour passer la CI est interdit ([`CLAUDE.md`](../../CLAUDE.md)).
- Chaque endpoint a au moins un test dans la même PR ([`CONTRIBUTING.md`](../../CONTRIBUTING.md)).
- La couverture mesure l'exécution, pas la vérification : J7 et la revue des assertions compensent.

**Budget de temps** : cible de **moins de 15 minutes** de temps réel par PR, ce qui est aussi le
`timeout-minutes` actuel. Chemin critique estimé : J6 ou J1 (5 min) puis J8 et J9 (8 min), soit
environ 13 min. Le cumul des minutes runner (environ 35 min) reste gratuit sur un dépôt public.
Ces durées sont des estimations à mesurer au premier passage (voir §8).

## 5. Comment les outils suivent les 4 indicateurs

Cette section reprend [L1 §4](../qualite/L1-dossier-qualite.md#4-où-les-indicateurs-apparaissent).

| Indicateur | Outil qui mesure | Où on le lit | Ce qui bloque |
|---|---|---|---|
| I1 Couverture | JaCoCo (J1), puis Sonar sur le code neuf (J3) | Résumé « Indicateurs qualité » de chaque exécution ; rapport JaCoCo en artefact (14 jours) ; tableau de bord Sonar | `verify` échoue sous 70 % ; gate Sonar sous 80 % sur le nouveau code |
| I2 Dette et duplication | SonarQube (J3) | Commentaire de PR et tableau de bord Sonar ; résumé CI | Gate Sonar : note A et duplication ≤ 3 % |
| I3 Vulnérabilités et secrets | Trivy (J5, J6), Gitleaks (J4), ZAP (J9) | Résumé CI ; rapports SARIF dans l'onglet Security de GitHub ; dérogations dans `.trivyignore.yaml` | Un seul contrôle rouge bloque la fusion |
| I4 Performance | JMeter (hors PR), Micrometer vers Prometheus et Grafana | Rapport JMeter archivé ; tableau de bord Grafana (S6) ; logs dans Loki | Gate du jalon J4, pas de la PR |

Le [journal des indicateurs](../qualite/journal-indicateurs.md) est relevé chaque vendredi. Une
valeur hors seuil devient une tâche du sprint suivant. Le résumé de la CI affiche déjà les 4
lignes ; celles qui ne sont pas outillées portent « prévu Sx », ce qui rend visible ce qui manque.

## 6. Évolution des contrôles requis du ruleset de `main`

Ruleset actuel : PR obligatoire, 0 approbation (compte unique), pas de force-push, aucun contournement.

| Sprint | Contrôles requis ajoutés | Total |
|---|---|---|
| S0 (en place) | `Build, tests et couverture (troc-service)`, `Build de l'image Docker` | 2 |
| S4 | Analyse SonarQube (gate) | 3 |
| S5 | Gitleaks, Trivy fs, Tests d'intégration ; le scan Trivy image s'ajoute dans `Build de l'image Docker` sans nouveau nom | 6 |
| S6 | Tests d'acceptation, Déploiement k3d, ZAP baseline | 9 |
| S7 | Aucun (JMeter reste une gate de jalon) | 9 |

Un contrôle n'est rendu requis qu'après **trois exécutions vertes consécutives** sur `main`,
sinon un job instable bloquerait tout le monde. Le renommage d'un contrôle requis le rend
« en attente » : les noms ne changent plus une fois figés.

## 7. Outils hors stack

Aucun outil hors de la stack validée n'est nécessaire au pipeline minimal. Les ajouts suivants
sont des **propositions, ADR requise** avant toute utilisation :

- **cosign** (signature d'image) : prouve l'origine de l'image publiée.
- **Syft** (SBOM) : inventaire des composants, utile à Trivy et à l'audit.
- **Argo CD** (déploiement GitOps) : inutile pour une démo k3d, à étudier pour la V2.
- Outil d'accessibilité automatisé (axe, Pa11y) : voir [L1](../qualite/L1-dossier-qualite.md).

## 8. Hypothèses et points à vérifier par le Lead Dev

Hypothèses :

1. Les durées du §4 sont des estimations, non des mesures.
2. J2 est isolé de J1 par un profil Maven ; la couverture I1 reste calculée sur J1 seul tant
   que ce n'est pas décidé autrement.
3. ZAP (S5) tourne sur l'image démarrée dans le job ; en S6 il passe sur le chart déployé sur k3d.
4. Le registre d'images (GHCR, intégré à GitHub) reste à confirmer ; la publication a lieu en S6.
5. Aucun secret n'est nécessaire en PR depuis un fork : les secrets (jeton Sonar) vivent dans
   GitHub Secrets, et J3 n'est pas lancé sur les PR de forks.

À vérifier :

- [ ] **SonarQube Cloud ou Community** : non tranché ici, réservé à l'ADR de T15
  ([L1 §3](../qualite/L1-dossier-qualite.md#3-comment-le-blocage-est-réellement-obtenu)). Le schéma vaut pour les deux, seule l'analyse de PR change.
- [ ] Retirer `needs: build-test` de `docker-image` (gain d'environ 4 min, coût : image construite même si les tests échouent).
- [ ] Le budget de 15 min par PR est acceptable ; sinon J9 passe en exécution sur `main` seulement.
- [ ] Le ruleset est bien actif avec les deux contrôles requis (capture au dossier de soutenance).
- [ ] Le workflow de tag (`release.yml`) et la publication d'image restent en S6 ; ils n'existent pas aujourd'hui.

## 9. Incohérences relevées dans les fichiers existants

- [`CONTRIBUTING.md`](../../CONTRIBUTING.md) annonçait « PR + CI verte + 1 revue » ; il est aligné sur le ruleset (0 approbation, compte unique) par la PR de T01.
- [ADR-0008](../adr/0008-ci-github-actions.md) place ZAP en S5 et le déploiement Helm en S6 : ZAP exige une application démarrée (hypothèse 3).
- ADR-0008 dit « main protégée (CI verte + revue) » : même écart que ci-dessus.
- `ci.yml` : `cancel-in-progress: true` s'applique aussi aux push sur `main`, ce qui peut annuler une exécution de `main` ; limiter à `pull_request`.
- `ci.yml` : l'ADR-0008 prévoit Trivy en S5, le commentaire du job image dit « S5-S6 » ; I4 y est « prévu S6-S7 (T25) » alors que L1 cite T23 et T25.
- [`Dockerfile`](../../services/troc-service/Dockerfile) : les images de base sont épinglées par tag mobile (`21-jdk-noble`), pas par digest.
