# L6 — Architecture technique (modèle C4 et zones de sécurité)

- **Tâche** : T09 (issue #15) — niveau N3 (score 7/8)
- **Statut** : consolidé en S3, **proposé** : gate N3 du Lead Dev (second avis contradicteur, puis validation des ADR 0010 à 0014)
- **Rédigé par** : agent-archi ; décisions issues de la référence commune du sprint 3

## Sommaire

| Vue | Fichier | Ce qu'on y trouve | Statut |
|---|---|---|---|
| C4 niveau 1 — Contexte | [c4-1-contexte.md](c4-1-contexte.md) | Utilisateurs, plateforme, Keycloak, systèmes externes | Consolidé S3 |
| C4 niveau 2 — Conteneurs | [c4-2-conteneurs.md](c4-2-conteneurs.md) | Traefik, `troc-service` (web, API, relais, consommateur), Keycloak, PostgreSQL, RabbitMQ, observabilité ; points ouverts fermés | Consolidé S3 |
| Vue déploiement | [c4-3-deploiement.md](c4-3-deploiement.md) | Local k3d et cible OVHcloud MKS Paris ; namespaces = zones | Nouveau S3 |
| Zones et flux | [zones-securite.md](zones-securite.md) | Matrice des flux, contrôles par zone, séquence US3 avec outbox, NIS 2 article 21 | Nouveau S3 |
| C4 niveau 3 — Composants | — | Détail interne de `troc-service` | S5, quand le code de US1 à US3 existe |
| Contrat d'API | [../api/README.md](../api/README.md) | OpenAPI 3.1 v1 et schéma de l'événement `AnnoncePubliee` | Figé S3 |

## Comment lire ces documents

1. Commencer par le **contexte** : qui utilise la plateforme, et ce qui est hors V1.
2. Puis les **conteneurs** : chaque cadre est une zone de sécurité ; chaque flèche donne le
   protocole et le port.
3. Puis le **déploiement** : où tourne chaque conteneur, en démo (k3d) et en cible (OVHcloud).
4. Enfin les **zones** : la matrice des flux dit ce qui est autorisé ; tout le reste est refusé.

Les diagrammes sont en Mermaid (C4 et flowchart), rendus par GitHub et versionnés avec le
code. Chaque diagramme montre les zones Z0 à Z4. Toute décision est justifiée par un ADR.

## Zones de sécurité

| Zone | Namespace | Contenu | Règle d'entrée |
|---|---|---|---|
| Z0 Internet | — | Navigateurs des membres, modérateurs, admins | — |
| Z1 Bordure | `kube-system` (Traefik de k3s) en local ; `pme-bordure` en cible | Traefik, terminaison TLS | HTTPS uniquement (TLS 1.2 min), HSTS ; 80 redirige vers 443 |
| Z2 Applicative | `pme-app` | `troc-service` (API + front Thymeleaf + consommateur), Keycloak | Depuis Z1 sur 8080 ; JWT ou session OIDC vérifiés par l'application ; scrape depuis Z4 |
| Z3 Données | `pme-donnees` | PostgreSQL (bases `troc` et `keycloak`, utilisateurs distincts), RabbitMQ | Depuis Z2 seulement (5432, 5672), identifiants par Secret |
| Z4 Outillage | `pme-outillage` | Prometheus, Grafana, Loki | Accès humain par `kubectl port-forward` seulement |
| Gestion | `cert-manager` | cert-manager | Pas d'entrée réseau |

Règle commune : NetworkPolicy **deny-all** dans chaque namespace `pme-*`, puis ouverture flux par
flux ([matrice](zones-securite.md#3-matrice-des-flux)).

## Décisions (ADR)

| ADR | Décision | Statut |
|---|---|---|
| [0004](../adr/0004-postgresql.md) | PostgreSQL 17 | Accepté |
| [0005](../adr/0005-rabbitmq.md) | RabbitMQ, exchange `annonces` (note T09 : noms définitifs) | Accepté |
| [0006](../adr/0006-keycloak.md) | Keycloak, realm `pme` | Accepté |
| [0007](../adr/0007-kubernetes-helm.md) | Kubernetes et Helm (note T09 : bordure Traefik) | Accepté |
| [0010](../adr/0010-traefik-remplace-ingress-nginx.md) | Remplacer Ingress NGINX par Traefik | Proposé |
| [0011](../adr/0011-front-thymeleaf-dans-troc-service.md) | Front Thymeleaf servi par `troc-service` | Proposé |
| [0012](../adr/0012-outbox-et-consommateur-idempotent.md) | Outbox transactionnelle et consommateur idempotent | Proposé |
| [0013](../adr/0013-hebergement-ovhcloud-mks-paris.md) | Cible OVHcloud Managed Kubernetes, Paris | Proposé |
| [0014](../adr/0014-contrat-api-design-first.md) | Contrat d'API design-first, OpenAPI 3.1, `/api/v1` | Proposé |

## Contraintes du sujet et réponse de l'architecture

| Contrainte | Réponse | Où |
|---|---|---|
| Hébergement UE | Démo k3d locale ; cible OVHcloud Paris, PostgreSQL managé en UE | [ADR-0013](../adr/0013-hebergement-ovhcloud-mks-paris.md) |
| Sécurité forte | Zones et deny-all, OIDC + MFA, TLS, bordure maintenue, contrat d'erreurs sûr | [zones-securite.md](zones-securite.md) |
| RGAA | Rendu serveur Thymeleaf, HTML natif | [ADR-0011](../adr/0011-front-thymeleaf-dans-troc-service.md) |
| Coût | Un seul déployable applicatif ; coût cible à chiffrer en T24 ; Traefik déjà dans k3s | ADR-0011, 0013, 0010 |
| Compétences | Java et Spring partout ; pas de chaîne JavaScript ; aucune nouvelle brique pour l'outbox | ADR-0011, 0012 |
| NIS 2 (volontaire) | Correspondance article 21 → composants | [zones-securite.md §6](zones-securite.md#6-nis-2--mesures-de-larticle-21--composants-de-larchitecture) |
