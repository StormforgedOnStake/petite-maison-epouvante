# L4 — Cartographie des compétences et action de formation

- **Tâche** : T06 (issue #12) — niveau N2 (score 3/8 : incertitude 1, composants 0, sécurité 0, coût d'erreur 2)
- **Compétence évaluée** : C5 « Faciliter la montée en compétences des développeurs »
- **Consigne** : 1.1.3 — cartographier les compétences, proposer une action de formation, sans moutons à 5 pattes
- **Statut** : proposé, revue N2 ; en attente de la lecture du diff par le Lead Dev

## 1. Profils de l'équipe cible

Les profils existants viennent du contexte de l'entreprise. Les niveaux de chacun sont des **hypothèses** (voir §8).

| Code | Profil | Statut | Rôle dans le projet |
|---|---|---|---|
| LD | Architecte logiciel, ex-lead developer (le Lead Dev) | Existant | Décide, relit, pilote l'orchestrateur ([organisation IA](../conventions/organisation-ia.md)) |
| JR | Deux développeur·euse·s juniors (« 5 ans d'expérience en alternance ») | Existant | Codent US1 à US3, passent les PR |
| TS | Technicien SI existant | Existant, partiel | Garde le SI actuel ; reste hors périmètre V1 |
| FS | Fondateur, administrateur systèmes et réseaux (ex-ESN) | Existant, ponctuel | Aide sur DNS, TLS, réseau, supervision |
| FA | Fondateur, architecte de solution (ex-ESN) | Existant, ponctuel | Relit l'architecture ([C4](../architecture/c4-2-conteneurs.md)) |
| DO | Ingénieur·e DevOps / plateforme | **Embauche proposée**, temps plein | Cluster, Helm, pipeline, observabilité |
| QA | Testeur·se QA avec sensibilité accessibilité | **Embauche proposée**, mi-temps | Cucumber, charge, grille RGAA |
| SE | Renfort sécurité externe | **Prestation**, environ 8 jours sur le projet | Revue IAM, modèle de menaces, scans |

Pourquoi ces trois renforts (chaque ligne renvoie à la matrice du §4) :

- **DO** : Kubernetes (K2), Helm (K3) et CI/CD (C1) n'ont aucun porteur au niveau 3 dans l'équipe présente. Les tâches T10, T14, T15, T23 et T24 en dépendent ([backlog](../backlog/backlog.csv)).
- **QA** : BDD (Q2), charge (Q3) et RGAA (A1) n'ont aucun porteur. Les tâches T21, T22 et T25 en dépendent.
- **SE** : IAM (S1), sécurité applicative (S2) et scans (S3) n'ont aucun porteur au niveau 3. Un temps plein ne se justifie pas pour un prototype. Une prestation couvre T11, T16 et T27.

Limites volontaires, contre le « mouton à 5 pattes » :

- Personne n'est visé au niveau 4 sur plus de 4 compétences, toutes dans son domaine.
- Le DO ne code pas le métier ; le QA ne gère pas le cluster ; le SE n'écrit pas les US.
- Le LD vise le niveau 3 en plateforme, pas 4 : il relit, il n'exploite pas.

## 2. Échelle de niveau

| Niveau | Nom | Observable |
|---|---|---|
| 0 | Aucune | Ne connaît pas l'outil ou le concept. |
| 1 | Notions | Explique à quoi sert l'outil. Suit un tutoriel avec aide. |
| 2 | Autonome guidé | Rejoue un README ou réalise un cas courant seul·e. Demande de l'aide hors cas courant. |
| 3 | Autonome | Réalise, diagnostique et corrige un incident. Relit la PR d'un pair sur ce sujet. |
| 4 | Référent | Conçoit, arbitre via un ADR, forme les autres. Prévoit les cas limites. |

## 3. Méthode

- Compétences tirées de la stack validée (ADR [0002](../adr/0002-socle-java-spring-boot.md) à [0009](../adr/0009-indicateurs-qualite.md)) et des tâches du [backlog](../backlog/backlog.csv).
- Cible = niveau requis pour tenir les tâches du rôle d'ici la soutenance d'avril 2027.
- Écart = cible moins actuel. Il est en **gras** quand il vaut 2 ou plus.
- Pour DO, QA et SE : « actuel » = niveau exigé au recrutement.
- Colonne « Trou » : **oui** si personne dans l'équipe présente (LD, JR, TS, FS, FA) n'est au niveau 3 ou plus aujourd'hui.

## 4. Matrice profils × compétences (actuel → cible)

| Domaine | Compétence | LD | JR (×2) | TS | FS | FA | DO | QA | SE | Trou |
|---|---|---|---|---|---|---|---|---|---|---|
| Développement | D1 Java 21, Spring Boot 4.2, API REST | 3→4 | 2→3 | 1→1 | 1→1 | 2→2 | 2→2 | 2→2 | 1→1 | non |
| Développement | D2 Architecture, C4, ADR | 4→4 | 1→2 | 1→1 | 2→2 | 3→3 | 2→3 | 1→2 | 2→2 | non |
| Données | P1 PostgreSQL, modèle, requêtes | 3→3 | 2→3 | 2→2 | 3→3 | 3→3 | 2→3 | 2→2 | 1→1 | non |
| Messaging | M1 RabbitMQ, AMQP, outbox | 2→3 | 1→2 | 1→1 | 2→2 | 2→2 | 2→3 | 1→2 | 0→1 | oui |
| Sécurité | S1 OIDC, Keycloak, Spring Security | 2→3 | **0→2** | 1→1 | 2→2 | 2→2 | 2→3 | 1→2 | 3→3 | oui |
| Sécurité | S2 Sécurité applicative (OWASP, STRIDE) | 2→3 | 1→2 | 1→1 | 2→2 | 2→2 | 2→2 | 2→2 | 4→4 | oui |
| Sécurité | S3 Scans et secrets (Trivy, Gitleaks, ZAP) | 1→2 | **0→2** | 1→1 | 2→2 | 1→1 | 2→3 | 1→2 | 3→3 | oui |
| Conteneurs | K1 Docker, image multi-stage non-root | 2→3 | 2→2 | 2→2 | 3→3 | 2→2 | 3→3 | 1→1 | 1→1 | non |
| Conteneurs | K2 Kubernetes, Traefik (Ingress), cert-manager | **1→3** | **0→2** | 1→1 | 2→2 | 2→2 | 3→4 | 0→1 | 1→1 | oui |
| Conteneurs | K3 Helm, NetworkPolicies, HPA | **1→3** | **0→2** | 0→1 | 1→2 | 1→1 | 3→4 | 0→1 | 1→2 | oui |
| CI/CD | C1 GitHub Actions, quality gates | 2→3 | 1→2 | 1→1 | 2→2 | 1→1 | 3→4 | 2→2 | 1→2 | oui |
| Qualité | Q1 JUnit, Testcontainers | 3→3 | 2→3 | 1→1 | 1→1 | 2→2 | 2→2 | 3→3 | 1→1 | non |
| Qualité | Q2 BDD Cucumber, RestAssured | 2→2 | 1→2 | 0→0 | 0→0 | 1→1 | 1→1 | 3→4 | 0→0 | oui |
| Qualité | Q3 Charge JMeter, lecture des courbes | 1→2 | 0→1 | 1→1 | 2→2 | 2→2 | 2→2 | 3→3 | 0→0 | oui |
| Observabilité | O1 Micrometer, Prometheus, Grafana, Loki | 1→2 | 0→1 | 2→2 | 3→3 | 2→2 | 3→4 | 1→2 | 1→1 | non |
| Accessibilité | A1 RGAA, Thymeleaf accessible | 1→2 | 1→2 | 0→0 | 0→0 | 1→1 | 0→0 | 2→3 | 0→0 | oui |
| Pilotage IA | IA1 Brief, relecture, routage N1-N3 | 3→4 | 1→2 | 0→1 | 0→0 | 1→1 | 1→2 | 1→2 | 1→1 | non |

Justification des niveaux actuels (hypothèses) :

- **LD** : ex-lead developer, donc fort en Java, en architecture et en tests (3 à 4). Il pilote déjà l'orchestrateur (IA1 = 3). Il n'a pas d'exploitation Kubernetes, d'où K2 et K3 à 1.
- **JR** : « 5 ans en alternance » donne de l'expérience Java et SQL (niveau 2), mais peu d'exploitation. Kubernetes, Keycloak et les scans sont supposés inconnus (0).
- **TS, FS, FA** : profils hérités du SI existant. FS est fort en réseau, base de données et supervision. FA est fort en architecture. Aucun n'est chargé de la V1 au quotidien, donc leurs cibles restent stables.
- **DO, QA, SE** : niveaux exigés dans l'offre de poste ou le cahier des charges de la prestation.

Lecture : 10 compétences sur 17 ont un trou. Les écarts de niveau 2 se concentrent sur K2, K3, S1 et S3, et touchent les juniors comme le LD.

## 5. Les 3 écarts les plus critiques

| Rang | Écart | Constat | Risque et tâches touchées | Planning |
|---|---|---|---|---|
| 1 | **K2 + K3 Kubernetes, Helm** | LD 1→3, JR 0→2, aucun porteur ≥ 3 | Bloque tout le reste : Keycloak et RabbitMQ tournent sur le cluster ([ADR-0007](../adr/0007-kubernetes-helm.md)). T10 (N3), T14, T24 (N3). Une erreur de TLS ou de NetworkPolicy se paie en démo. | S3 (T10) puis S6 (T24) |
| 2 | **S1 OIDC, Keycloak, Spring Security** | JR 0→2, LD 2→3 | Faille de contrôle d'accès sur la modération (US2). Impact sécurité fort. T11 (N3), T18. | S3 (T11), S5 (T18) |
| 3 | **S3 + C1 Scans et pipeline** | JR 0→2 sur S3, personne ≥ 3 | Les indicateurs I2 et I3 du [dossier qualité](../qualite/L1-dossier-qualite.md) deviennent des échecs de CI que les juniors ne savent pas lire. T15, T16. | S4 (T15), S5 (T16) |

Les écarts RGAA (A1) et charge (Q3) existent aussi, mais le QA embauché à mi-temps les couvre avant S6.

## 6. Action de formation : « Kubernetes en conditions réelles sur nos bacs à sable »

### 6.1 Pourquoi cet écart

- Il est le premier dans le planning (S3).
- Il conditionne les deux autres : Keycloak (T11) et RabbitMQ (T12) se déploient sur le cluster ; le pipeline (T15) déploie par Helm.
- Il touche l'ensemble des développeurs, pas seulement les juniors.
- Il n'attend pas l'embauche du DO, dont la date d'arrivée est inconnue (voir §8).

### 6.2 Public et prérequis

| Public | Effectif | Rôle |
|---|---|---|
| LD, JR ×2 | 3 apprenants | Participants |
| FS | 1 | Formateur interne pour la journée 3 |
| Formateur externe, spécialiste Kubernetes | 1 | Journées 1 et 2 |

Prérequis : poste Ubuntu avec Docker, `kubectl`, `helm`, `k3d` installés ; Java 21 ; lecture d'[ADR-0007](../adr/0007-kubernetes-helm.md) et du [C4 conteneurs](../architecture/c4-2-conteneurs.md). Les bacs à sable T10 à T12 sont livrés (voir §6.5).

### 6.3 Objectifs pédagogiques mesurables

À la fin, chaque apprenant sait :

1. **O1** — dessiner de mémoire le chemin d'une requête HTTPS (Ingress, Service, Pod) en 10 minutes, sans notes.
2. **O2** — rejouer seul·e le README du bac à sable T10 sur un poste vierge en moins d'1 h.
3. **O3** — modifier un chart Helm (valeurs, sondes, ressources) puis le valider avec `helm lint` et un déploiement.
4. **O4** — diagnostiquer 3 incidents injectés en moins de 15 min chacun, avec `kubectl describe` et `kubectl logs`.

### 6.4 Programme

| Jour | Théorie (environ 30 %) | Atelier (environ 70 %) | Animateur |
|---|---|---|---|
| 0 (0,5 j) | — | Pré-test : O1 à O4 notés, sans aide | LD |
| 1 | Pod, Deployment, Service, Namespace, sondes liveness et readiness ; Ingress | Rejouer T10 : cluster k3d, déploiement du `troc-service`, Ingress Traefik | Externe |
| 2 | TLS et cert-manager ; Helm (templates, values, `lint`) ; ressources et limites | Écrire le chart du `troc-service` ; émettre un certificat de test ; premier jet de NetworkPolicy | Externe |
| 3 | Réseau, DNS, diagnostic ; lecture d'événements et de logs | Déployer Keycloak (T11) et RabbitMQ (T12) ; 3 incidents injectés (image introuvable, sonde en échec, certificat en attente) | FS |
| 4 (0,5 j) | — | Post-test : mêmes épreuves que le jour 0, avec des incidents différents | LD |

Format : 3 apprenants en binômes tournants ; chacun est tour à tour pilote et copilote. Le LD ne prend pas le clavier avant que le binôme ait essayé 10 minutes.

### 6.5 Modalités

- **Externe** pour les journées 1 et 2 : le LD n'a pas le niveau pour former (K2 = 1). Le support est le dépôt, pas un cours générique.
- **Interne** (FS) pour la journée 3 : il connaît réseau et supervision, il anime les incidents.
- **Pair programming** : 2 sessions de 2 h après la formation, sur T14 (squelette et chart Helm), un junior pilote, l'autre relit.
- **Revue de code** : la PR de T14 est relue par le LD ; il commente avec les mots de l'échelle du §2.
- **Dépendances** : T10 livré avant le jour 1 ; T11 et T12 avant le jour 3. Sinon, le jour 3 utilise des manifestes provisoires et le décalage est noté dans le sprint.

### 6.6 Coût en jours-personne

| Poste | Calcul | Jours-personne |
|---|---|---|
| Apprenants (LD, JR ×2) | 3 personnes × 4 jours (0,5 + 3 + 0,5) | 12,0 |
| Formateur externe | 2 jours d'animation + 0,5 de préparation | 2,5 |
| FS, formateur interne | 1 jour d'animation + 0,5 de préparation | 1,5 |
| LD, préparation des incidents et des tests | 1 jour (hors présence comme apprenant) | 1,0 |
| Pair programming de suivi | 2 sessions de 2 h × 2 personnes | 1,0 |
| **Total** | | **18,0** |

Dont 12 jours de temps apprenants et 6 jours d'encadrement. Un coût en euros dépend du tarif du formateur externe : voir §8.

### 6.7 Calendrier

Sprints du planning (voir §8) : S2 du 11 au 22 janvier (jalon J1 le 22), S3 du 25 janvier au 5 février (jalon J2 le 5), S4 du 8 au 19 février.

| Date | Étape |
|---|---|
| 11-22 janv. (S2) | Réserver le formateur externe ; FS prépare les incidents ; installation des postes Ubuntu |
| Avant le 29 janv. (S3) | T10 livré ; avant le 2 févr. : T11 et T12 livrés |
| Lundi 1 févr. (S3), matin | Jour 0, pré-test |
| Mardi 2 et mercredi 3 févr. (S3) | Jours 1 et 2, formateur externe |
| Jeudi 4 févr. (S3) | Jour 3, FS |
| 8-12 févr. (S4) | Jour 4, post-test le lundi 8 matin ; pair programming sur T14 |
| 15-19 févr. (S4) | Mesure à froid : un junior rejoue T10 seul (voir §6.8) ; T13 (rapport d'expérimentation) sert de support |

### 6.8 Évaluation

| Moment | Mesure | Critère de réussite |
|---|---|---|
| Avant (jour 0) | Pré-test O1 à O4 | Sert de base : on attend des niveaux 0 à 1 |
| Après (jour 4) | Même grille, incidents différents | Chaque apprenant valide O1, O3 et O4 ; **O2 en moins d'1 h** |
| À froid (S4) | Un·e junior rejoue le bac à sable T10 seul·e, chronométré·e, sans le LD | Moins d'1 h, README non modifié ; sinon le README est corrigé et le test refait |
| Preuve de transfert | La PR du chart Helm de T14 est portée par un junior | CI verte ([workflow](../../.github/workflows/ci.yml)), gate Sonar verte une fois T15 livré, 0 commentaire bloquant du LD sur K2 ou K3 |

Résultat visé : K2 et K3 passent à 2 pour JR et à 2 pour LD (niveau 3 visé en S6, avec T24 et l'arrivée du DO). Le résultat est reporté dans la matrice du §4 et dans le [journal](../qualite/journal-indicateurs.md) du sprint. Si le test à froid échoue, le LD décide d'une journée de rappel ; la décision est tracée.

## 7. Mesures continues de montée en compétences

| Mesure | Fréquence | Effet attendu | Trace |
|---|---|---|---|
| Pair programming junior / junior, puis junior / DO | 2 h par semaine | Transfert de pratique, pas seulement de théorie | Note dans le sprint |
| Revue de PR avec la grille de l'échelle (§2) | Chaque PR (une PR = une tâche, [CONTRIBUTING](../../CONTRIBUTING.md)) | Retour ciblé et daté | Commentaires de PR |
| README rejouables (T13 et suivants) | À chaque bac à sable | Un junior rejoue seul ; un README flou est corrigé | Fichier du dépôt |
| ADR | À chaque décision structurante ([ADR-0001](../adr/0001-enregistrer-les-decisions.md)) | Un junior rédige un ADR par sprint, le LD le relit | `docs/adr/` |
| Brief IA relu | Chaque tâche confiée à un sous-agent | Un junior rédige le brief standard de [CLAUDE.md](../../CLAUDE.md) ; le LD le corrige | Brief dans l'issue |
| Relecture d'un livrable IA avec « hypothèses et points à vérifier » | Chaque retour de sous-agent | On apprend à ne pas déléguer la compréhension | PR et commentaires |
| Point mensuel sur la matrice | 1 fois par mois jusqu'à avril | Mise à jour des niveaux, décisions de rappel | Ce fichier, en PR |
| Passage de relais DO → juniors | À l'arrivée du DO | Le DO anime une session sur T24 | Support dans le dépôt |

Le jury technique peut vérifier les traces : commentaires de PR, README, ADR et briefs sont dans le dépôt.

## 8. Hypothèses et points à vérifier par le Lead Dev

**Hypothèses prises**

1. Les niveaux actuels du §4 sont des hypothèses, argumentées par le contexte. Aucun test n'a été passé. Le jour 0 les mesure.
2. Découpage des sprints : celui du planning du doc de gestion de projet (S2 du 11 au 22 janvier, S3 du 25 janvier au 5 février, S4 du 8 au 19 février ; J1 le 22 janvier, J2 le 5 février).
3. Le DO et le QA arrivent après S4. La formation ne dépend donc pas d'eux.
4. FS est disponible 1,5 jour sur la période. Il n'est pas payé en plus : c'est le temps de fondateur.
5. Le cluster de démo est k3d local (hypothèse H4 du [cadrage](../cadrage/T01-cadrage-v1.md), validée le 2026-12-16).
6. Le SE est une prestation d'environ 8 jours ; ce chiffre est une estimation, pas une donnée du dépôt.

**Points à vérifier**

- [ ] Quel est le tarif d'un formateur externe ? Aucun montant en euros n'est donné ici, faute de source dans le dépôt. À titre d'ordre de grandeur à confirmer : 2 jours d'animation.
- [ ] T10, T11 et T12 seront-ils livrés avant les jours 1 et 3 ? Sinon, décaler ou prévoir des manifestes provisoires.
- [ ] Les niveaux de LD, FS et FA sont-ils corrects ? Le LD doit pouvoir les défendre en soutenance.
- [ ] Le profil « technicien SI » est-il bien hors V1 ? Si non, ajouter Kubernetes à sa cible.
- [ ] Les juniors sont-ils deux et formés ensemble ? Le test à froid suppose qu'un des deux n'a pas préparé le README.
- [ ] La gate Sonar de T15 sera-t-elle livrée avant la mesure du §6.8 ? Sinon, seule la CI actuelle sert de preuve.
- [ ] Les trois embauches et la prestation sont-elles réalistes en budget et en délai ? La consigne n'impose pas de limite, mais le jury jugera le réalisme.
- [ ] Les écarts S1 et S3 (rangs 2 et 3) restent sans action de formation dédiée dans ce livrable : le Lead Dev confirme qu'ils sont couverts par la revue du SE et le pair programming.
