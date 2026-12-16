# Architecture Decision Records

| ADR | Titre | Statut |
|---|---|---|
| [0001](0001-enregistrer-les-decisions.md) | Enregistrer les décisions sous forme d'ADR | Accepté |
| [0002](0002-socle-java-spring-boot.md) | Socle Java 21 et Spring Boot 4.2 | Accepté |
| [0003](0003-monorepo.md) | Un monorepo unique | Accepté |
| [0004](0004-postgresql.md) | PostgreSQL comme base de données | Accepté |
| [0005](0005-rabbitmq.md) | RabbitMQ pour les notifications asynchrones | Accepté |
| [0006](0006-keycloak.md) | Keycloak comme fournisseur d'identité | Accepté |
| [0007](0007-kubernetes-helm.md) | Kubernetes et Helm pour le déploiement | Accepté |
| [0008](0008-ci-github-actions.md) | GitHub Actions et flux trunk-based | Accepté |
| [0009](0009-indicateurs-qualite.md) | Piloter la qualité par 4 indicateurs à seuil bloquant | Proposé |
| [0010](0010-traefik-remplace-ingress-nginx.md) | Remplacer Ingress NGINX par Traefik | Proposé |
| [0011](0011-front-thymeleaf-dans-troc-service.md) | Servir le front en Thymeleaf depuis troc-service | Proposé |
| [0012](0012-outbox-et-consommateur-idempotent.md) | Publier par outbox transactionnelle et consommer de façon idempotente | Proposé |
| [0013](0013-hebergement-ovhcloud-mks-paris.md) | Héberger la cible sur OVHcloud Managed Kubernetes (Paris) | Proposé |
| [0014](0014-contrat-api-design-first.md) | Figer le contrat d'API en design-first (OpenAPI 3.1, /api/v1) | Proposé |

Notes ajoutées en T09 : [0005](0005-rabbitmq.md) (noms définitifs de l'exchange et de la clé,
renvoi à 0012) et [0007](0007-kubernetes-helm.md) (bordure Traefik, renvoi à 0010 et 0013).
Ces notes ne changent pas le statut des ADR acceptés.

Nouveau : copier [`0000-modele.md`](0000-modele.md), numéro suivant, statut « Proposé » ;
passage à « Accepté » après validation du Lead Dev en PR.
