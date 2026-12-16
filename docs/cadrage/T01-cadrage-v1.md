# T01 — Cadrage du périmètre V1 et hypothèses

- **Tâche** : T01 — niveau H (humain) : l'orchestrateur prépare, le Lead Dev décide.
- **Statut** : à valider par le Lead Dev (cocher chaque hypothèse ou la corriger en PR).

## Périmètre V1

La V1 livre **une** fonctionnalité métier complète et sécurisée : l'**espace de troc**
(US1 dépôt d'annonce, US2 modération, US3 notification), sur une plateforme Kubernetes
outillée (CI/CD, scans, observabilité). Le reste de la plateforme (vente, fanzine,
abonnements, recommandations, chat, enchères, caisse) est décrit dans les exigences (T07)
mais pas codé.

## Hypothèses

| # | Hypothèse | Pourquoi elle compte | Défaut proposé | Statut |
|---|---|---|---|---|
| H1 | Le POC est l'espace de troc | Fixe tout le backlog | — | ✅ validé le 2026-12-16 |
| H2 | Stack : Spring Boot, PostgreSQL, Keycloak, RabbitMQ, Kubernetes, GitHub Actions | Fixe les bacs à sable | — | ✅ validé le 2026-12-16 |
| H3 | Spring Boot **4.2** (et non 3) | Le doc de gestion de projet mentionne encore « Spring Boot 3 » | Aligner le doc sur l'ADR-0002 | ✅ ADR-0002 accepté ; doc à corriger |
| H4 | La démo tourne sur un cluster **k3d local** ; le cluster managé UE (Scaleway Kapsule ou OVHcloud) est décrit et chiffré, pas déployé | Coût et risque de démo ; l'exigence « hébergement UE » reste couverte par l'architecture | k3d en démo, cible UE documentée (T09, T24) | ☐ à valider |
| H5 | Rôles Keycloak : `membre`, `moderateur`, `admin` ; comptes de test créés par script, pas d'inscription en libre-service | Simplifie US1-US2 et la sécurité | Realm exporté en JSON (T11) | ☐ à valider |
| H6 | Données personnelles réduites au pseudonyme et à l'e-mail, uniquement des jeux de test | RGPD : aucune donnée réelle dans un prototype | Jeux de données fictifs | ☐ à valider |
| H7 | US3 : la notification est **stockée** et consultable via l'API (in-app) ; pas d'envoi d'e-mail en V1 | Le critère Gherkin dit « une notification lui est créée en moins de 5 s » | Notification en base, événement RabbitMQ | ☐ à valider |
| H8 | « Visible dans la recherche » (US2) = liste filtrable par catégorie et type, en SQL ; pas de moteur de recherche | Évite une brique hors stack | Filtres SQL paginés | ☐ à valider |
| H9 | Volumétrie de référence pour la charge : quelques milliers de membres actifs, 100 utilisateurs simultanés au pic | Justifie le seuil I4 du [dossier qualité](../qualite/L1-dossier-qualite.md) | ~30 req/s, think time 3 s | ☐ à valider |
| H10 | Le dépôt reste **public**, sans aucun secret | Rulesets de branche et SonarQube Cloud gratuits ; vitrine pour le jury | Public | ☐ à valider |
| H11 | Front : Thymeleaf (rendu serveur) plutôt que React | RGAA plus simple à tenir sur un seul écran | Décision en T09 (S3) | ☐ ouvert (T09) |
| H12 | Soutenance courant avril 2027, date exacte inconnue ; préparation finie le 2 avril | Fixe le planning | Marge réaffectée aux répétitions si la date est tardive | ☐ en attente de la date |

## Hors périmètre V1 (rappel)

Paiement, panier, commandes, suivi de colis ; liseuse et abonnements ; recommandation IA,
chat temps réel ; enchères, Evil Ed, festival en ligne ; caisse et stocks magasins ;
haute disponibilité multi-zones ; conformité RGAA complète (bonnes pratiques seulement sur
l'écran POC).

Toute demande hors de ce périmètre passe par l'orchestrateur et le Lead Dev (risque R7).
