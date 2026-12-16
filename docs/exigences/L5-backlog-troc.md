# L5 — Backlog de l'espace de troc (epic, user stories, critères Gherkin)

- **Tâche** : T08 (issue #14) — niveau N2 (score 4/8 : incertitude 1, composants 1, sécurité 1, coût d'erreur 1)
- **Compétences évaluées** : C8 « Réaliser le POC » (fonctionnalité clairement décrite, consigne 1.2.1) ; C2 « Politique de tests » (le respect de la fonctionnalité est démontré par des tests d'acceptation dans le pipeline, consigne 1.2.3)
- **Exigences de référence** : [L5-exigences-fonctionnelles.md](L5-exigences-fonctionnelles.md) (EF-TRO-01 à EF-TRO-05)
- **Hypothèses de cadrage** : [T01](../cadrage/T01-cadrage-v1.md) (H5 à H8, H11)
- **Statut** : proposé, revue N2 (CI verte + revue orchestrateur + lecture du diff par le Lead Dev)

## 1. Epic « Espace de troc »

**Objectif** : permettre à des membres d'échanger ou de donner des objets d'horreur et de
collection, avec une modération avant publication et une alerte sur leurs centres d'intérêt.

Découpage en trois stories, alignées sur les issues #4, #5 et #6 (identifiants conservés).

| Story | Issue | Titre | EF-TRO | Tâche | Sprint | Points |
|---|---|---|---|---|---|---|
| US1 | #4 | Déposer une annonce d'échange ou de don | 01 | T17 | S5 | 3 |
| US2 | #5 | Modérer une annonce (valider / refuser avec motif) | 03, 02 | T18 | S5 | 5 |
| US3 | #6 | Être notifié des annonces de mes centres d'intérêt | 04, 05 | T19 | S6 | 8 |

EF-TRO-02 (consulter les annonces publiées) n'a pas de story propre : elle est livrée avec
US2, car le critère « visible dans la recherche » en dépend (H8). L'écran Thymeleaf (H11) est
la tâche T22, hors de ces stories.

### Story map

| Activité | Déposer | Modérer | Consulter | Être alerté |
|---|---|---|---|---|
| Parcours cœur (V1) | US1 : créer l'annonce | US2 : valider / refuser | US2 : liste filtrée | US3 : notification |
| Soutien (V1) | Lire sa propre annonce | File des annonces en attente | Pagination | US3 : centres d'intérêt |
| Hors V1 | Modifier, supprimer, photos | Signalement, historique | Recherche plein texte | E-mail, push |

```mermaid
flowchart LR
    US1[US1 Dépôt] --> US2[US2 Modération + liste publiée]
    US2 --> US3[US3 Centres d'intérêt + notification]
    KC[T11 Keycloak] -.-> US1
    MQ[T12 RabbitMQ] -.-> US3
```

## 2. Choix de contrat proposés (hypothèses à valider en T09 et T17)

Ces choix complètent le contrat du [C4 niveau 2](../architecture/c4-2-conteneurs.md). Ils ne
sont pas décidés : le Lead Dev les valide, T09 puis T17 les figent.

| Élément | Choix proposé |
|---|---|
| Catégories | `FIGURINES`, `BD`, `FILMS`, `JEUX`, `AFFICHES`, `AUTRE` (majuscules, sensibles à la casse) |
| Types | `ECHANGE`, `DON` |
| États de l'objet (`etatObjet`) | `NEUF`, `BON`, `USAGE` |
| Statuts de l'annonce | `EN_ATTENTE`, `PUBLIEE`, `REFUSEE` |
| Décisions de modération | `VALIDER`, `REFUSER` |
| Rôles Keycloak (H5) | `membre`, `moderateur`, `admin` ; seul `moderateur` modère en V1 |
| Identifiants | UUID ; pseudonyme du membre = claim `preferred_username` |
| Format d'erreur | RFC 9457, `application/problem+json` : `type`, `title`, `status`, `detail`, `errors[]` (`champ`, `message`) |
| Pagination | `page` à partir de 0 (défaut 0), `taille` de 1 à 50 (défaut 20) ; réponse `contenu[]`, `page`, `taille`, `total` |

| Méthode et route | Rôle requis | Succès | Erreurs |
|---|---|---|---|
| `POST /api/v1/annonces` | membre | 201 + `Location` | 400, 401 |
| `GET /api/v1/annonces/{id}` | membre | 200 | 401, 404 |
| `GET /api/v1/annonces?categorie=&type=&page=&taille=` | membre | 200 (publiées seulement) | 400, 401 |
| `GET /api/v1/annonces/en-attente` | moderateur | 200 (plus anciennes d'abord) | 401, 403 |
| `POST /api/v1/annonces/{id}/moderation` | moderateur | 200 | 400, 401, 403, 404, 409 |
| `PUT /api/v1/membres/moi/centres-interet` | membre | 200 | 400, 401 |
| `GET /api/v1/membres/moi/centres-interet` | membre | 200 | 401 |
| `GET /api/v1/membres/moi/notifications` | membre | 200 | 401 |

Un membre sans le rôle requis reçoit 403 ; une annonce non publiée demandée par un tiers
reçoit 404 (et non 403) pour ne pas révéler son existence.

## 3. Diagramme d'états de l'annonce

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : dépôt (US1)
    EN_ATTENTE --> PUBLIEE : valider (US2)
    EN_ATTENTE --> REFUSEE : refuser avec motif (US2)
    PUBLIEE --> [*]
    REFUSEE --> [*]
```

`PUBLIEE` et `REFUSEE` sont finaux en V1 : toute nouvelle décision renvoie 409. L'événement
`AnnoncePubliee` n'est émis qu'à la transition vers `PUBLIEE`.

**Qui voit quoi**

| Statut | Auteur | Autre membre | Modérateur |
|---|---|---|---|
| EN_ATTENTE | oui | non (404) | oui, via la file |
| PUBLIEE | oui | oui | oui |
| REFUSEE | oui, avec le motif | non (404) | oui |

## 4. US1 — Déposer une annonce d'échange ou de don (#4)

**En tant que** membre connecté, **je veux** déposer une annonce d'échange ou de don **afin
de** proposer un objet à la communauté après modération.

- **EF couverte** : EF-TRO-01. **Estimation** : 3 points. **Dépendance** : T11 (jeton Keycloak).
- **Champs** : `titre` (3 à 100 caractères), `description` (10 à 2000), `categorie`, `type`,
  `etatObjet` : tous obligatoires. Le serveur fixe `statut = EN_ATTENTE`, l'auteur (claim du
  jeton) et la date ; il ignore tout ce que le client envoie à leur place.
- **Contrat** : `POST /api/v1/annonces` → 201, `Location`, corps avec `id` et `statut`.
- **Critères d'acceptation** : [us1-depot-annonce.feature](../../services/troc-service/src/test/resources/features/us1-depot-annonce.feature)
  - créée « en attente » avec 201 : US1-01, US1-02, US1-03 ;
  - sans jeton valide, 401 : US1-04 ;
  - champ obligatoire manquant, 400 avec détail : US1-05 (plus US1-06, US1-07).
- **Sécurité** : authentification par JWT ; validation des entrées côté serveur (longueurs,
  listes fermées) ; anti-affectation de masse (US1-08) ; propriété des données (US1-09, US1-10).
- **INVEST** : indépendante (hors jeton Keycloak) ; négociable (champs, bornes) ; apporte de
  la valeur seule ; estimable (3 points) ; petite (une route) ; testable (10 scénarios).

## 5. US2 — Modérer une annonce (#5)

**En tant que** modérateur, **je veux** valider ou refuser une annonce en attente **afin que**
seules les annonces conformes soient publiées.

- **EF couvertes** : EF-TRO-03 (EF-TRO-02 pour la liste publiée). **Estimation** : 5 points.
  **Dépendances** : US1, T11 (rôle `moderateur`).
- **Règles** : seule une annonce `EN_ATTENTE` se modère. Le refus exige un `motif` non blanc
  de 1 à 500 caractères ; la validation l'ignore. Les décisions sont atomiques (verrou
  optimiste) : de deux modérations simultanées, une seule réussit.
- **Contrat** : `POST /api/v1/annonces/{id}/moderation` avec `{"decision": "VALIDER"}` ou
  `{"decision": "REFUSER", "motif": "…"}` → 200 avec le nouveau statut.
- **Critères d'acceptation** : [us2-moderation-annonce.feature](../../services/troc-service/src/test/resources/features/us2-moderation-annonce.feature)
  - validée devient « publiée » et visible dans la recherche : US2-01, US2-13, US2-14 ;
  - membre sans rôle modérateur, 403 : US2-05, US2-06, US2-12 ;
  - refus avec motif obligatoire : US2-02, US2-03 ;
  - erreurs transverses : 401 (US2-07, US2-15), 404 (US2-08), 409 (US2-09, US2-10), 400 (US2-04, US2-16).
- **Sécurité** : contrôle du rôle côté serveur (pas seulement dans l'écran) ; un membre ne
  voit jamais la file d'attente ; motif borné et échappé à l'affichage.
- **INVEST** : dépend d'US1 pour ses données de test, mais livrable seule avec elles ;
  négociable (décisions, bornes) ; estimable ; taille limite (5 points, deux routes de
  lecture en plus) ; testable (16 scénarios).

## 6. US3 — Être notifié des annonces de mes centres d'intérêt (#6)

**En tant que** membre, **je veux** déclarer mes catégories d'intérêt et être notifié quand
une annonce correspondante est publiée **afin de** ne pas manquer un objet qui m'intéresse.

- **EF couvertes** : EF-TRO-04, EF-TRO-05. **Estimation** : 8 points (niveau N3 au backlog).
  **Dépendances** : US2 (événement `PUBLIEE`), T12 (RabbitMQ), T11.
- **Règles** : `PUT` remplace la liste entière (0 à 6 catégories, sans doublon). À la
  publication, une notification est créée pour chaque membre abonné à la catégorie, sauf
  l'auteur. Notification (H7) : `id`, `annonceId`, `categorie`, `titre`, `creeLe`, `lue`,
  stockée en base, lue via `GET /api/v1/membres/moi/notifications`. Pas d'e-mail en V1.
  Une même annonce ne crée qu'une notification par membre, même si l'événement est livré
  deux fois (livraison au moins une fois).
- **Délai** : notification présente dans l'API **moins de 5 s** après la réponse de la
  modération. Le test interroge l'API toutes les 100 ms et échoue après 5 s.
- **Critères d'acceptation** : [us3-notification-centres-interet.feature](../../services/troc-service/src/test/resources/features/us3-notification-centres-interet.feature)
  - abonné « figurines », annonce publiée, événement et notification sous 5 s : US3-05, US3-06 ;
  - aucune notification pour une annonce refusée : US3-07 (et en attente : US3-08) ;
  - pas de notification hors abonnement : US3-09, US3-10, US3-11 ;
  - centres d'intérêt (EF-TRO-04) : US3-01 à US3-04 ; robustesse : US3-12 ; confidentialité : US3-13, US3-14.
- **Sécurité** : authentification sur les trois routes ; un membre ne lit que ses
  notifications (filtre par le claim du jeton, jamais par un paramètre) ; événement sans
  donnée personnelle (identifiant et catégorie de l'annonce) ; file avec dead-letter queue.
- **INVEST** : dépendante d'US2 (assumé, ordonnancement S6) ; négociable (format) ;
  estimable ; **grosse** : à découper en US3a (centres d'intérêt) et US3b (notification) si
  elle dépasse le sprint ; testable (14 scénarios).

## 7. Stratégie de test des stories

Pyramide : unitaires (JUnit, Mockito, sans Spring) > intégration (Testcontainers PostgreSQL
et RabbitMQ, T20) > acceptation API (Cucumber et RestAssured, T21). Les fichiers `.feature`
sont la source des tests d'acceptation ; chaque scénario porte son identifiant `USx-nn`.
Les règles de validation se testent d'abord en unitaire, l'acceptation vérifie le contrat.

| Scénarios | Unitaire | Intégration | Acceptation | Ce que le test prouve |
|---|---|---|---|---|
| US1-01, 02 | service de dépôt | repository (PostgreSQL) | oui | création `EN_ATTENTE`, 201, persistance |
| US1-03, 05, 06, 07 | validateur (toutes les bornes) | — | oui | 400 et détail du champ, bornes exactes |
| US1-04, US2-07, US2-15, US3-04, US3-14 | — | filtre JWT (jeton expiré, mauvais émetteur) | oui | 401 sans jeton valide |
| US1-08 | mappage DTO vers entité | — | oui | statut et auteur fixés par le serveur |
| US1-09, 10, US2-12, US3-13 | règle de visibilité | requêtes filtrées par auteur | oui | pas de fuite entre membres (404, liste vide) |
| US2-01, 02 | machine à états | transaction + base | oui | transitions, motif conservé, liste mise à jour |
| US2-03, 04, 16 | validateur du motif et des filtres | — | oui | 400 sur motif, décision, paramètres |
| US2-05, 06 | — | `@PreAuthorize` avec rôles réels | oui | 403 sans rôle `moderateur` |
| US2-08, 09 | machine à états (409) | — | oui | 404 et 409, statut inchangé |
| US2-10 | — | deux threads, verrou optimiste | partiel | une seule décision, un seul événement |
| US2-11, 13, 14 | — | requêtes SQL filtrées et paginées (H8) | oui | filtres, tri, total, pagination |
| US3-01 à 03 | validateur des catégories | repository | oui | remplacement de la liste, 400 |
| US3-05, 06 | sélection des destinataires | publication et consommation (RabbitMQ réel) | oui | événement publié, notification < 5 s |
| US3-07, 08, 09, 10, 11 | sélection des destinataires | consommateur réel | oui | aucune notification hors cible |
| US3-12 | idempotence du consommateur | contrainte d'unicité en base | non | pas de doublon à la redélivrance |

Principes de pilotage :

- Les scénarios tagués `@integration` (US2-10, US3-12) s'exécutent aussi en Cucumber mais
  leur preuve principale vient des tests Testcontainers (T20).
- Une absence de notification se prouve par une **barrière** (step « une fois les
  événements traités ») : file vide et consommateur au repos, sans attendre 5 s à vide.
- Les steps sont déclaratifs : seules les clauses Alors citent le contrat (statut HTTP).
- Données : pseudonymes fictifs (`lucie_m`, `marc_b`, `zoe_k`, `nadia_mod`, `yann_mod`).
- Le build Maven ne casse pas : ces fichiers sont des ressources ; Cucumber arrive en T21.

## 8. Definition of Ready et de Done

[Definition of Done](../conventions/definition-of-done.md) : CI verte (couverture ≥ 70 %),
quality gate, revue selon le niveau, critères Gherkin couverts par des tests automatisés,
documentation à jour, Lead Dev capable d'expliquer le changement.

**Ready (rappel)** : livrable identifié (L5, L8), score et niveau, sous-agent assigné,
critères vérifiables. Ici : US1 et US2 sont prêtes dès que le Lead Dev valide §2 ; US3 exige
en plus la décision d'architecture RabbitMQ de T09.

## 9. Hypothèses prises

1. Routes, énumérations, bornes, pagination et format d'erreur de §2 : ma proposition, non décidée.
2. Les critères des issues #4 à #6 sont reformulés tels quels ; les scénarios ajoutés sont des compléments.
3. `GET /annonces` exige un jeton : pas de consultation anonyme en V1 (cohérent avec H5, sans inscription libre).
4. L'`admin` ne modère pas en V1 (le C4 ne cite que `moderateur`).
5. L'auteur n'est pas notifié de sa propre annonce ; une annonce `REFUSEE` reste visible de son auteur avec le motif.
6. EF-TRO-02 est portée par US2 (pas de story séparée) ; les identifiants EF-TRO sont ceux de [L5-exigences-fonctionnelles.md](L5-exigences-fonctionnelles.md).

## 10. Points à vérifier par le Lead Dev

1. **Incohérence ADR / C4** : l'ADR-0005 nomme l'exchange `annonces` (topic, clé par catégorie), le C4 `annonces.publiees`. Les scénarios disent seulement « publié sur RabbitMQ » ; à trancher en T09 / T12.
2. ✅ Choix de §2 validés par le Lead Dev le 2026-12-16 ; T09 et T17 les figent.
3. ✅ Décidé le 2026-12-16 : un modérateur ne modère pas sa propre annonce (403) ; scénario à ajouter en T18.
4. Publication fiable de l'événement (outbox ou après commit, ouvert au C4) : sans outbox, US3-05 peut échouer si le service s'arrête entre commit et publication.
5. ✅ Décidé le 2026-12-16 : US3 est découpée en US3a (centres d'intérêt, EF-TRO-04) et US3b (notification, EF-TRO-05) ; backlog et issues mis à jour en S6.
6. H5 à H8 ont été validées par le Lead Dev le 2026-12-16 : le backlog s'appuie dessus.
7. Les noms de steps seront figés en T21 ; la table des comptes de test doit correspondre au realm exporté en T11.
8. Contenu des annonces : aucun assainissement HTML décidé (échappement à l'affichage Thymeleaf, à confirmer avec le scan ZAP, T16).
