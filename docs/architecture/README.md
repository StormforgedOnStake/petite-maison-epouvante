# Architecture (modèle C4)

| Niveau | Fichier | Statut |
|---|---|---|
| 1 - Contexte | [c4-1-contexte.md](c4-1-contexte.md) | Brouillon sprint 0 |
| 2 - Conteneurs | [c4-2-conteneurs.md](c4-2-conteneurs.md) | Brouillon sprint 0, à consolider en S3 (T09) |
| 3 - Composants | — | S5, quand le code de US1-US3 existe |

Les diagrammes sont écrits en Mermaid (syntaxe C4), rendus nativement par GitHub, et
versionnés avec le code. Les décisions qui les justifient sont dans [`../adr/`](../adr/README.md).

## Zones de sécurité

| Zone | Contenu | Règle d'entrée |
|---|---|---|
| Z0 Internet | Navigateurs des membres, modérateurs, admins | — |
| Z1 Bordure | Ingress NGINX + cert-manager | HTTPS uniquement (TLS 1.2+), HSTS |
| Z2 Applicative | troc-service, front, Keycloak | Jeton OIDC valide, NetworkPolicy depuis Z1 |
| Z3 Données | PostgreSQL, RabbitMQ | Accès depuis Z2 seulement, identifiants par Secret K8s |
| Z4 Outillage | Prometheus, Grafana, Loki | Accès interne, authentifié |
