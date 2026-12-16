# ADR-0004 : PostgreSQL comme base de données

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T09

## Contexte

Les annonces de troc ont un modèle relationnel stable (membre, annonce, catégorie, centre
d'intérêt, notification), avec des transitions d'état à garantir (modération). Les données
doivent rester en UE, chez un cloud français.

## Décision

PostgreSQL 17, migrations versionnées (Flyway, ajouté avec US1), accès via Spring Data JPA.

## Conséquences

- Transactions ACID pour le workflow de modération ; recherche plein texte native suffisante pour la V1.
- Offre managée disponible chez les hébergeurs UE (Scaleway, OVHcloud).
- Tests d'intégration via Testcontainers (T20).
