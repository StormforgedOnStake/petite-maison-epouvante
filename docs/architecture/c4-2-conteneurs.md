# C4 niveau 2 — Conteneurs (V1 POC)

```mermaid
C4Container
    title Conteneurs - Espace de troc (V1)

    Person(membre, "Membre / Modérateur")

    Boundary(z1, "Z1 Bordure") {
        Container(ingress, "Ingress NGINX + cert-manager", "Kubernetes", "Terminaison TLS, HSTS, routage")
    }

    Boundary(z2, "Z2 Applicative") {
        Container(front, "Front troc", "React ou Thymeleaf", "Dépôt, liste, modération ; bonnes pratiques RGAA")
        Container(troc, "troc-service", "Java 21, Spring Boot 4.2", "API REST annonces, modération, centres d'intérêt ; resource server OAuth2")
        Container(notif, "Consommateur de notifications", "Spring Boot (module de troc-service en V1)", "Crée les notifications à partir des événements")
        Container(kc, "Keycloak", "Keycloak 26", "Realm pme : rôles membre, modérateur, admin")
    }

    Boundary(z3, "Z3 Données") {
        ContainerDb(db, "PostgreSQL", "PostgreSQL 17", "Annonces, centres d'intérêt, notifications")
        ContainerQueue(mq, "RabbitMQ", "RabbitMQ 4", "Exchange annonces.publiees")
    }

    Boundary(z4, "Z4 Outillage") {
        Container(obs, "Observabilité", "Prometheus, Grafana, Loki", "Métriques, tableaux de bord, logs")
    }

    Rel(membre, ingress, "Utilise", "HTTPS")
    Rel(ingress, front, "Route /", "HTTP interne")
    Rel(ingress, troc, "Route /api", "HTTP interne")
    Rel(ingress, kc, "Route /auth", "HTTP interne")
    Rel(front, kc, "Connexion (Authorization Code + PKCE)", "OIDC")
    Rel(front, troc, "Appelle avec jeton", "REST / JSON")
    Rel(troc, kc, "Valide les JWT (JWKS)", "HTTPS")
    Rel(troc, db, "Lit / écrit", "JDBC")
    Rel(troc, mq, "Publie AnnoncePubliee", "AMQP")
    Rel(mq, notif, "Délivre", "AMQP")
    Rel(notif, db, "Écrit les notifications", "JDBC")
    Rel(obs, troc, "Scrape /actuator/prometheus", "HTTP")
```

## Flux clés

1. **US1 dépôt** : front → `POST /api/v1/annonces` (JWT membre) → statut `EN_ATTENTE` en base.
2. **US2 modération** : modérateur → `POST /api/v1/annonces/{id}/moderation` (rôle `moderateur`) → `PUBLIEE` ou `REFUSEE` (motif obligatoire).
3. **US3 notification** : sur `PUBLIEE`, publication d'un événement `AnnoncePubliee` sur RabbitMQ ; le consommateur crée une notification pour chaque membre abonné à la catégorie (< 5 s).

## Points ouverts (à trancher en S3, T09)

- Consommateur de notifications : module interne de `troc-service` (choix V1 par défaut) ou service séparé.
- Front : React (SPA) ou Thymeleaf (rendu serveur, plus simple pour le RGAA).
- Publication fiable de l'événement : pattern outbox ou publication après commit.
