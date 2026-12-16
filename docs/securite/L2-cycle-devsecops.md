# L2 — Cycle de vie DevSecOps et mesures de sécurité par étape

- **Tâche** : T04 (issue #10) — niveau N2 (score 4/8 : incertitude 1, composants 1, sécurité 1, coût d'erreur 1)
- **Compétence évaluée** : C3 « Définir la politique de sécurité »
- **Liens** : [L1 Dossier qualité](../qualite/L1-dossier-qualite.md) (indicateur I3), [L3 Pipeline CI/CD](../cicd/L3-pipeline-cicd.md) (détail des jobs J1 à J9), [C4 conteneurs](../architecture/c4-2-conteneurs.md) (zones Z1 à Z4)
- **Statut** : proposé, revue N2 (orchestrateur, puis lecture du diff par le Lead Dev)

## 1. Principe

DevSecOps = intégrer la sécurité à chaque étape du cycle, et non en fin de projet. Une mesure
est utile si elle **s'exécute automatiquement**, **bloque** quand elle échoue et **laisse une
preuve** (fichier, rapport, ligne du [journal des indicateurs](../qualite/journal-indicateurs.md)).

Trois vocabulaires sont utilisés, sans mélange :

- **STRIDE** : Spoofing, Tampering, Repudiation, Information disclosure, Denial of service, Elevation of privilege.
- **OWASP Top 10 2021** (notés `A0x:2021`) pour l'application web.
- **OWASP API Security Top 10 2023** (notés `APIx:2023`) pour l'API REST de `troc-service`.

Légende des états : **en place** (un fichier du dépôt le prouve), **prévu Sx (Txx)** (au
backlog, pas encore réalisé), **proposition, ADR requise** (hors stack validée, pas engagé),
**non prouvé par le dépôt** (réglage externe, preuve à joindre).

## 2. La boucle

```mermaid
flowchart LR
    P[Plan] --> C[Code] --> B[Build] --> T[Test] --> R[Release] --> D[Deploy] --> O[Operate] --> M[Monitor]
    M -. "alertes, relevé du vendredi, dérogations, audit T27" .-> P
```

## 3. Mesures par étape

Les jobs J1 à J9 renvoient à [L3](../cicd/L3-pipeline-cicd.md). Indicateurs : I1 couverture, I2 dette,
I3 vulnérabilités et secrets, I4 charge ([L1](../qualite/L1-dossier-qualite.md)).

### 3.1 Plan

Menace principale : **A04:2021** Insecure Design ; STRIDE, toutes catégories, avant d'écrire le code.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Zones de confiance Z1 à Z4 et flux autorisés | C4 niveau 2 | [c4-2-conteneurs.md](../architecture/c4-2-conteneurs.md) | en place | — (alimente les NetworkPolicies) |
| Modèle de menaces STRIDE par user story (US1 à US3) | Tableau S/T/R/I/D/E dans la PR de la story | Section « Menaces » de chaque PR ; synthèse en L10 | prévu S5 (T17, T18), S6 (T19), synthèse S7 (T27) | I3 (indirect) |
| Exigences de sécurité dans les critères d'acceptation (401 sans jeton, 403 sans rôle `moderateur`, motif de refus obligatoire) | Gherkin | [us1](../../services/troc-service/src/test/resources/features/us1-depot-annonce.feature), [us2](../../services/troc-service/src/test/resources/features/us2-moderation-annonce.feature), [us3](../../services/troc-service/src/test/resources/features/us3-notification-centres-interet.feature) | en place (S2, T08) ; exécutés en S6 (T21) | — |
| Case « Sécurité » dans chaque PR, ADR pour toute technologie nouvelle | Modèle de PR, ADR | [pull_request_template.md](../../.github/pull_request_template.md), [CLAUDE.md](../../CLAUDE.md) | en place | — |

### 3.2 Code

Menaces principales : **A08:2021** Software and Data Integrity Failures (code non relu) ;
**A07:2021** Identification and Authentication Failures (secrets codés en dur) ; STRIDE I et T.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Fusion par PR relue, squash merge, pas de push sur `main` | Ruleset GitHub de `main` | Règle écrite dans [CONTRIBUTING.md](../../CONTRIBUTING.md) ; ruleset lui-même : capture à joindre | règle en place ; ruleset non prouvé par le dépôt | I1 à I3 (contrôles requis) |
| Relecture par le Lead Dev selon le niveau N1 à N3, tracée dans la PR | CODEOWNERS (désigne le relecteur ; approbation non exigée par le ruleset car le dépôt n'a qu'un compte) | [CODEOWNERS](../../.github/CODEOWNERS), [modèle de PR](../../.github/pull_request_template.md) | en place | — |
| Aucun secret dans Git | `.env` et `*.key`, `*.pem` ignorés | [.gitignore](../../.gitignore) | en place | I3 |
| Détection de secrets : commits de la PR, historique complet en job planifié | Gitleaks (J4) | Rapport du job | prévu S5 (T16) | I3 |
| Configuration sûre par défaut : pas de trace d'exception ni de message d'erreur renvoyés, Actuator limité à `health,info` | Spring Boot | [application.yaml](../../services/troc-service/src/main/resources/application.yaml) | en place | — |
| Validation des entrées de l'API | Bean Validation | Dépendance `spring-boot-starter-validation` dans [pom.xml](../../services/troc-service/pom.xml) ; usage dans US1 | dépendance en place ; usage prévu S5 (T17) | I2 |

### 3.3 Build

Menaces principales : **A06:2021** Vulnerable and Outdated Components ; **A08:2021** (chaîne
d'approvisionnement) ; STRIDE T.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Versions épinglées (parent Spring Boot 4.2.0, JaCoCo, wrapper Maven) | Maven | [pom.xml](../../services/troc-service/pom.xml), [ADR-0002](../adr/0002-socle-java-spring-boot.md) | en place | I3 |
| Mises à jour hebdomadaires Maven, GitHub Actions, Docker (pas de saut de version majeure du JRE) | Dependabot | [dependabot.yml](../../.github/dependabot.yml) | en place | I3 |
| Analyse de composition des dépendances (J5), sortie en échec sur HIGH ou CRITICAL | Trivy fs | Rapport du job | prévu S5 (T16) | I3 |
| Image multi-stage, JRE seul, utilisateur 10001 non-root | Docker | [Dockerfile](../../services/troc-service/Dockerfile), job `docker-image` de [ci.yml](../../.github/workflows/ci.yml) | en place | I3 (après J6) |
| CI au moindre privilège (`permissions: contents: read`), actions épinglées en version majeure | GitHub Actions | [ci.yml](../../.github/workflows/ci.yml), [ADR-0008](../adr/0008-ci-github-actions.md) | en place | — |
| Épinglage des actions par SHA de commit, base d'image par digest | Pratique | — | proposition, ADR requise | I3 |

### 3.4 Test

Menaces principales : **A01:2021** Broken Access Control ; **API1:2023** Broken Object Level
Authorization ; **API5:2023** Broken Function Level Authorization ; **A03:2021** Injection.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Analyse statique (SAST) et quality gate, attendue avec `sonar.qualitygate.wait=true` (J3) | SonarQube | Statut de la gate sur la PR | prévu S4 (T15) | I2, I1 nouveau code |
| Tests d'autorisation : 401 sans jeton, 403 pour un membre sur la modération, refus de modifier l'annonce d'autrui | JUnit, Spring Security Test, puis Cucumber / RestAssured (J7) | Rapports Surefire ; `.feature` | prévu S5 (T18), S6 (T21) | I1 |
| Tests d'intégration sur vrais PostgreSQL et RabbitMQ (J2) | Testcontainers | Rapports Surefire | prévu S5 (T20) | I1 |
| Tests unitaires et seuil de couverture 70 % bloquant (J1) | JUnit, JaCoCo | [pom.xml](../../services/troc-service/pom.xml), [ci.yml](../../.github/workflows/ci.yml) | en place | I1 |
| DAST passif sur l'application déployée (J9), règles `FAIL` pour le risque High | OWASP ZAP baseline | `.zap/rules.tsv`, rapport du job | prévu S5-S6 (T16) | I3 |

Limite : ZAP baseline est passif et non authentifié. Il ne voit pas API1:2023 ni API5:2023 ;
ces risques reposent sur les tests d'autorisation, puis sur l'audit T27.

### 3.5 Release

Menaces principales : **A08:2021** (artefact altéré ou non traçable) ; STRIDE T.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Image étiquetée par SHA de commit, jamais `latest` | Docker, GitHub Actions | Tag `pme/troc-service:${{ github.sha }}` dans [ci.yml](../../.github/workflows/ci.yml) | en place (construction ; publication prévue S6) | — |
| Image scannée avant publication, échec sur HIGH ou CRITICAL (J6) | Trivy image | Rapport du job | prévu S5 (T16) | I3 |
| Traçabilité PR, commit, image | Squash merge, Conventional Commits, `Refs: Txx` | [CONTRIBUTING.md](../../CONTRIBUTING.md) | en place | — |
| SBOM CycloneDX de l'image | Trivy (outil déjà retenu) | Artefact du job | proposition, ADR requise (hors périmètre actuel de T16) | I3 |
| Signature et vérification d'image (cosign), génération de SBOM (Syft) | cosign, Syft | — | proposition, ADR requise | — |

### 3.6 Deploy

Menaces principales : **A05:2021** Security Misconfiguration ; **A02:2021** Cryptographic
Failures (transport) ; STRIDE S, T, E.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Déploiement reproductible, par SHA, depuis la CI (J8) | Helm sur k3d | Chart `infra/` | prévu S6 (T24) | — |
| TLS et HSTS en bordure Z1 | Traefik (remplace Ingress NGINX, retiré en mars 2026), cert-manager | [ADR-0010](../adr/0010-traefik-remplace-ingress-nginx.md), C4 | prouvé en bac à sable S3 (T10) ; cible S6 (T24) | — |
| NetworkPolicies par zone : refus par défaut ; Z3 joignable depuis `troc-service` et le consommateur seulement ; Z4 limité au scrape | NetworkPolicy | Manifestes du chart | prévu S6 (T24) | — |
| `securityContext` : `runAsNonRoot`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]`, `readOnlyRootFilesystem` avec `emptyDir` sur `/tmp` | Helm | Manifestes du chart | prévu S6 (T24) | — |
| Secrets en Secret Kubernetes, valeurs injectées au déploiement, jamais dans `values.yaml` | Kubernetes, secrets GitHub | Chart et workflow | prévu S6 (T24) | I3 (Gitleaks) |
| Contrôle des manifestes (`trivy config`) | Trivy | — | proposition, ADR requise | I3 |
| Politiques d'admission (Kyverno), coffre de secrets (Vault) | Kyverno, Vault | — | proposition, ADR requise | — |

### 3.7 Operate

Menaces principales : **API2:2023** Broken Authentication ; **API4:2023** Unrestricted
Resource Consumption ; STRIDE S, D, E.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Authentification OIDC (Authorization Code + PKCE), `troc-service` valide les JWT, aucun mot de passe stocké | Keycloak 26, Spring Security | [ADR-0006](../adr/0006-keycloak.md) ; realm exporté en JSON | décidé ; prévu S3 (T11), S5 (T18) | — |
| Rôles `membre`, `moderateur`, `admin` ; moindre privilège | Keycloak | Realm JSON | prévu S3 (T11) | — |
| Jetons d'accès courts (5 min proposées), MFA pour `moderateur` et `admin`, blocage après échecs répétés | Keycloak | Realm JSON | prévu S3 (T11), valeurs à valider | — |
| Limitation de débit sur `/api` | Traefik (middleware RateLimit) | Annotations du chart | prévu S6 (T24) | I4 (indirect) |
| Sauvegardes PostgreSQL chiffrées en UE et export du realm | Offre managée du cluster UE ([ADR-0004](../adr/0004-postgresql.md)) | Procédure de restauration testée | décrit en cible ; non déployé en démo | — |
| Surface d'exposition réduite : seuls `/`, `/api`, `/auth` routés ; Actuator limité | Traefik, Spring Boot | C4, [application.yaml](../../services/troc-service/src/main/resources/application.yaml) | application.yaml en place ; routage prévu S6 (T24) | I3 |

### 3.8 Monitor

Menaces principales : **A09:2021** Security Logging and Monitoring Failures ; STRIDE R (nier avoir
modéré une annonce) et D.

| Mesure | Outil ou pratique | Preuve ou artefact | État | Indicateur |
|---|---|---|---|---|
| Logs applicatifs centralisés, sans mot de passe, jeton ni e-mail en clair ; rétention courte | Loki | Tableau de bord | prévu S6 (T23) | — |
| Métriques et alertes (pics de 401 et 403, taux de 5xx, p95 serveur, file de rebut RabbitMQ non vide) | Prometheus, Grafana ; Alertmanager hors stack, à trancher | Règles d'alerte versionnées | prévu S6 (T23) | I4 |
| Journal d'audit des décisions de modération (qui, quand, motif) | Table PostgreSQL, log structuré | Code US2 | prévu S5 (T18) | — |
| Relevé hebdomadaire des indicateurs et des dérogations ouvertes (0 attendue à J4) | Journal | [journal-indicateurs.md](../qualite/journal-indicateurs.md) | en place (I3 non outillé avant S5) | I1 à I4 |
| Scans planifiés : historique complet Gitleaks, Trivy sur l'image publiée | GitHub Actions (`schedule`) | Workflow | prévu S5 (T16) | I3 |
| Audit OWASP Top 10 et STRIDE, puis plan de remédiation | Revue N3 | L10 | prévu S7 (T27, T28) | I3 |
| Procédure de notification d'incident (NIS 2 art. 23, RGPD art. 33) | Procédure écrite : [NIS2-applicabilite §5](../securite/NIS2-applicabilite.md) | Document de procédure | décrite, hors V1 | — |
| Détection d'intrusion à l'exécution (Falco) | Falco | — | proposition, ADR requise | — |

## 4. Shift-left : où chaque contrôle arrête une faille

Règle : une faille doit être arrêtée par le contrôle **le plus tôt** possible, les suivants
servent de filet.

| Faille type | Arrêtée d'abord par | Filet suivant | Limite connue |
|---|---|---|---|
| Endpoint de modération sans contrôle de rôle (API5:2023) | Critère d'acceptation 403 (Plan), test d'autorisation (T18) | Cucumber J7, audit T27 | ZAP baseline ne la détecte pas |
| Accès à l'annonce d'un autre membre (API1:2023) | Modèle de menaces US1 (Plan), test par identifiant tiers | J7, audit T27 | Idem |
| Secret poussé dans un commit | `.gitignore` (Code), Gitleaks J4 sur la PR | Scan planifié de l'historique | Un secret publié est considéré compromis : le révoquer, ne pas se contenter de réécrire l'historique |
| CVE dans une bibliothèque | Dependabot (Build) | Trivy fs J5 ; Trivy image J6 | Une CVE publiée après la fusion n'est vue que par le scan planifié |
| Injection SQL | Requêtes paramétrées JPA, règles SonarQube J3 | Testcontainers J2 | Analyse statique incomplète |
| En-têtes manquants, cookies mal configurés, erreurs bavardes | `application.yaml` (Code), ZAP J9 | Audit T27 | ZAP baseline passif seulement |
| Conteneur en root, réseau ouvert entre zones | Dockerfile (Build), `securityContext` et NetworkPolicies (Deploy) | Revue du Lead Dev (CODEOWNERS sur `/infra/`) | Contrôle automatique d'admission : proposition, ADR requise |
| Montée en charge utilisée comme déni de service | Limitation de débit (Operate) | Alertes Prometheus, JMeter hors PR | Test de charge ponctuel |

### Politique de dérogation (identique à L1, indicateur I3)

Seuils de blocage, identiques à [L1](../qualite/L1-dossier-qualite.md) : **0 CRITICAL et 0 HIGH**
(Trivy), **0 secret** (Gitleaks), **0 alerte ZAP de risque High**. Les risques moyens et bas
sont traités à l'audit (T27).

1. Aucun seuil n'est baissé et aucun scan n'est désactivé pour obtenir une CI verte.
2. Seule exception : une dérogation Trivy dans `.trivyignore.yaml` avec la CVE, la raison et
   `expired_at` à **7 jours au plus**, ajoutée par une PR relue par le Lead Dev.
3. À expiration, le contrôle redevient rouge sans intervention ; il faut corriger ou renouveler par une nouvelle PR.
4. Les dérogations ouvertes sont comptées chaque vendredi dans le journal (cible : 0 à J4, le 26 mars).

## 5. Conformité : RGPD, NIS 2 et hébergement UE

| Sujet | Position | État |
|---|---|---|
| Données traitées | Pseudonyme et e-mail seulement ; le texte libre des annonces est à surveiller en modération | Hypothèse H6 du [cadrage](../cadrage/T01-cadrage-v1.md) |
| Jeux de données | Fictifs uniquement (démo, Testcontainers, comptes de test créés par script) | Prévu S3 (T11), S5 (T20) |
| Minimisation | Aucune autre donnée personnelle ; notifications stockées en base, pas d'e-mail envoyé en V1 (H7), donc aucun prestataire d'envoi | Cadrage |
| Hébergement cible | Cluster managé UE (Scaleway Kapsule ou OVHcloud, [ADR-0007](../adr/0007-kubernetes-helm.md)), PostgreSQL managé UE, Keycloak auto-hébergé dans l'UE | Décrit, non déployé en démo (H4) |
| Démo | k3d local : aucune donnée réelle, donc aucun transfert | Cadrage |
| Outils tiers hors UE | Code et CI sur GitHub ; SonarQube Cloud si retenu (ADR de T15). Ils ne reçoivent que du code et des données fictives | À confirmer |
| Logs | Pseudonyme ou identifiant interne, pas d'e-mail en clair, rétention courte | Prévu S6 (T23) |
| Droits des personnes (accès, effacement) | Suppression d'un membre : Keycloak puis annonces et notifications associées | Hors V1, à décrire en L10 |
| NIS 2 : applicabilité | Hypothèse : petite entreprise, donc probablement hors champ aujourd'hui ; bascule à 50 salariés ou 10 M€ (CA et bilan). Analyse dans [NIS2-applicabilite](../securite/NIS2-applicabilite.md) | À vérifier (effectif et CA non connus) |
| NIS 2 : référentiel volontaire | Les 10 mesures de l'article 21 servent de grille de contrôle de L2 (« conforme par conception ») | Correspondance en [NIS2-applicabilite §4](../securite/NIS2-applicabilite.md) |
| NIS 2 : suivi de la transposition | Loi adoptée le 15 décembre 2026, non promulguée ; décrets attendus ; test MonEspaceNIS2 à faire | Veille, [NIS2-applicabilite §6](../securite/NIS2-applicabilite.md) |

En production, il faudrait en plus un registre des traitements, une base légale, une durée de
conservation et un contrat de sous-traitance avec l'hébergeur. Ils sont hors périmètre du prototype.

## 6. Hypothèses

1. Le dépôt reste public et sans secret (H10) ; les rulesets GitHub sont donc disponibles.
2. Les noms de jobs J1 à J9 et leurs sprints sont ceux de la référence commune avec L3 ; en cas d'écart, L3 fait foi pour le détail.
3. Durée de vie du jeton d'accès de 5 minutes et MFA pour `moderateur` et `admin` : valeurs proposées, non encore testées.
4. Les actions de la section « proposition, ADR requise » ne sont pas engagées ; aucune n'est comptée comme livrée.
5. Le registre d'images de la publication (S6) reste à choisir ; il n'est pas supposé UE.
6. Aucune valeur de scan n'est citée : aucun scan de sécurité n'a encore tourné.

## 7. Points à vérifier par le Lead Dev

- [ ] Le ruleset de `main` est activé (PR obligatoire, contrôles requis, sans contournement) et une capture est jointe.
- [ ] Revue : le ruleset n'exige aucune approbation (compte unique) ; la revue selon le niveau est tracée dans la PR. Avec une vraie équipe, passer à 1 approbation obligatoire.
- [ ] Faux positifs Gitleaks et ZAP : L1 ne prévoit de dérogation que pour Trivy. Faut-il une règle équivalente (PR relue, justification) avant T16 ?
- [ ] SBOM par Trivy : à ajouter au périmètre de T16, ou à écarter.
- [ ] Choix de la politique d'épinglage des actions par SHA et des images par digest (ADR).
- [ ] Valeurs des jetons Keycloak et périmètre du MFA, à fixer en T11.
- [ ] Alertes : Grafana seul ou Alertmanager (hors stack, ADR).
- [ ] Je sais défendre devant le jury la limite de ZAP baseline (passif) et le rôle des tests d'autorisation.

## 8. Incohérences relevées dans les fichiers existants

- [CONTRIBUTING.md](../../CONTRIBUTING.md) annonçait « PR + CI verte + 1 revue » ; il est aligné sur le ruleset (0 approbation, compte unique) par la PR de T01. ADR-0008 garde « CI verte + revue » : à préciser.
- [C4](../architecture/c4-2-conteneurs.md) : Keycloak n'a aucune base de données dessinée, et la collecte Loki n'a aucun flux. Les NetworkPolicies de T24 en dépendront.
- C4 : le trafic Z1 vers Z2 est en HTTP clair (TLS terminé à l'Ingress). Risque accepté en V1, à écrire en L10.
- C4 prévoit `/actuator/prometheus`, absent de `management.endpoints.web.exposure.include` : à ajouter en T23 sans l'exposer par l'Ingress.
- [ADR-0008](../adr/0008-ci-github-actions.md) place ZAP en S5, alors que J9 exige l'application déployée (J8, S6) : ZAP ne peut tourner qu'après T24, ou sur une application démarrée dans le job (L1).
- Le `.gitignore` autorise `.env.example`, qui n'existe pas encore dans le dépôt.
- [Dockerfile](../../services/troc-service/Dockerfile) : le `HEALTHCHECK` utilise `sh` et `/dev/tcp`, que `dash` (Ubuntu) ne gère pas, donc le conteneur risque d'être « unhealthy ». À tester, c'est un défaut de fiabilité.
- Le backlog place le Dockerfile en T14 (S4) alors qu'il existe depuis S0.
