# C4 niveau 2 — Conteneurs (V1 POC)

- **Statut** : consolidé en S3 (T09) ; ADR-0010 à 0014 à l'état « Proposé » (gate N3 du Lead Dev)
- **Zones** : un cadre = une zone = un namespace Kubernetes ([zones-securite.md](zones-securite.md))

## Diagramme

```mermaid
C4Container
    title Conteneurs - Espace de troc V1 (zones Z0 à Z4)

    Boundary(z0, "Z0 Internet") {
        Person(membre, "Membre / Modérateur", "Navigateur")
    }

    Boundary(z1, "Z1 Bordure - kube-system en local, pme-bordure en cible") {
        Container(traefik, "Traefik", "Contrôleur Ingress de k3s", "TLS 1.2 min, HSTS, en-têtes de sécurité, 80 vers 443, routage par hôte")
    }

    Boundary(certm, "Namespace cert-manager (gestion, hors flux métier)") {
        Container(cm, "cert-manager", "v1.21.3", "Émet les certificats : CA locale pme-ca, Let's Encrypt en cible")
    }

    Boundary(z2, "Z2 Applicative - pme-app") {
        Container_Boundary(troc, "troc-service : un seul déployable, Java 21, Spring Boot 4.2") {
            Container(web, "Web", "Thymeleaf, fr.pme.troc.web", "Écrans dépôt, liste, modération ; client OIDC troc-web ; session serveur")
            Container(api, "API REST /api/v1", "Spring MVC, resource server JWT", "Annonces, modération, centres d'intérêt, notifications ; sans état")
            Container(relais, "Relais outbox", "Tâche planifiée 500 ms", "Publie evenement_sortant avec publisher confirms")
            Container(notif, "Consommateur", "Spring AMQP, fr.pme.troc.notification", "Crée les notifications, idempotent")
        }
        Container(kc, "Keycloak", "26.8.3", "Realm pme, rôles membre, moderateur, admin ; events d'audit")
    }

    Boundary(z3, "Z3 Données - pme-donnees") {
        ContainerDb(db, "PostgreSQL", "17", "Base troc (annonces, journal de modération, evenement_sortant, centres d'intérêt, notifications) ; base keycloak ; utilisateurs distincts")
        ContainerQueue(mq, "RabbitMQ", "4.4.2, vhost pme", "Exchange annonces (topic) ; file quorum troc.notifications ; DLX annonces.dlx")
    }

    Boundary(z4, "Z4 Outillage - pme-outillage") {
        Container(prom, "Prometheus", "Métriques", "Scrape /actuator/prometheus")
        Container(loki, "Loki", "Logs", "Logs applicatifs, audit Keycloak et modération (1 an)")
        Container(graf, "Grafana", "Tableaux de bord", "Lit Prometheus et Loki ; alertes")
    }

    Rel(membre, traefik, "Utilise", "HTTPS 443")
    Rel(traefik, web, "troc.pme.localhost /", "HTTP 8080")
    Rel(traefik, api, "troc.pme.localhost /api", "HTTP 8080")
    Rel(traefik, kc, "auth.pme.localhost", "HTTP 8080")
    Rel(web, kc, "Échange du code, JWKS", "HTTP 8080 interne")
    Rel(api, kc, "Clés JWKS", "HTTP 8080 interne")
    Rel(web, api, "Partage les services métier, appel Java en mémoire", "même processus")
    Rel(api, db, "Lit, écrit ; outbox dans la même transaction", "JDBC 5432")
    Rel(relais, db, "Lit evenement_sortant", "JDBC 5432")
    Rel(relais, mq, "Publie AnnoncePubliee", "AMQP 5672")
    Rel(mq, notif, "Délivre", "AMQP 5672")
    Rel(notif, db, "Écrit les notifications", "JDBC 5432")
    Rel(kc, db, "Base keycloak", "JDBC 5432")
    Rel(prom, api, "Scrape", "HTTP 8080")
    Rel(graf, prom, "Requêtes", "HTTP 9090")
    Rel(graf, loki, "Requêtes", "HTTP 3100")
    Rel(cm, traefik, "Fournit les Secrets TLS", "API Kubernetes")
```

Les quatre blocs « Web », « API », « Relais outbox » et « Consommateur » sont des **modules du
même conteneur** `troc-service` (un seul pod, une seule image). Ils sont dessinés séparément
pour montrer les flux ; le niveau 3 (S5) les détaillera. La collecte des logs (agent qui lit les
fichiers de logs des nœuds et les pousse vers Loki) est décrite dans la
[vue déploiement](c4-3-deploiement.md) : elle ne crée **aucun flux réseau depuis Z2**.

## Conteneurs

| Conteneur | Technologie et version | Zone / namespace | Responsabilité | ADR |
|---|---|---|---|---|
| Traefik | Contrôleur de k3s `v1.37.3-k3s1` en local ; chart Helm en cible | Z1 / `kube-system` (local), `pme-bordure` (cible) | Terminaison TLS, HSTS, en-têtes, redirection 80 vers 443, routage par hôte | [0010](../adr/0010-traefik-remplace-ingress-nginx.md) |
| cert-manager | v1.21.3 | `cert-manager` | Certificats : `pme-selfsigned` → `pme-ca` → `pme-ca-issuer` (local), `letsencrypt-prod` (cible) | [0007](../adr/0007-kubernetes-helm.md) |
| troc-service | Java 21, Spring Boot 4.2.0 | Z2 / `pme-app` | Web Thymeleaf, API `/api/v1`, relais outbox, consommateur | [0002](../adr/0002-socle-java-spring-boot.md), [0011](../adr/0011-front-thymeleaf-dans-troc-service.md), [0012](../adr/0012-outbox-et-consommateur-idempotent.md), [0014](../adr/0014-contrat-api-design-first.md) |
| Keycloak | 26.8.3 | Z2 / `pme-app` | Realm `pme`, clients `troc-web`, `troc-service`, `troc-tests` (bac à sable seulement) | [0006](../adr/0006-keycloak.md) |
| PostgreSQL | 17 (`postgres:17-alpine`) ; managé OVHcloud en cible | Z3 / `pme-donnees` (local) ; hors cluster, réseau privé (cible) | Bases `troc` et `keycloak`, utilisateurs distincts ; instance séparée pour Keycloak en cible | [0004](../adr/0004-postgresql.md), [0013](../adr/0013-hebergement-ovhcloud-mks-paris.md) |
| RabbitMQ | 4.4.2 (`rabbitmq:4.4.2-management-alpine`) | Z3 / `pme-donnees` | vhost `pme`, exchange `annonces`, file `troc.notifications`, DLQ | [0005](../adr/0005-rabbitmq.md), [0012](../adr/0012-outbox-et-consommateur-idempotent.md) |
| Prometheus, Grafana, Loki | Versions fixées en T23 | Z4 / `pme-outillage` | Métriques, tableaux de bord, alertes, logs | T23 |

## Flux clés

1. **US1 dépôt** : Web ou client API → `POST /api/v1/annonces` (JWT, rôle `membre`) → annonce
   `EN_ATTENTE` en base, 201 + `Location`.
2. **US2 modération** : modérateur → `POST /api/v1/annonces/{id}/moderation` (rôle
   `moderateur`, jamais sur sa propre annonce) → `PUBLIEE` ou `REFUSEE` (motif obligatoire) ;
   dans la même transaction : journal d'audit et ligne `evenement_sortant` si `PUBLIEE`.
3. **US3 notification** : le relais publie `AnnoncePubliee` sur `annonces` avec la clé
   `annonce.publiee.<categorie>` ; le consommateur crée une notification par membre abonné, sauf
   l'auteur, en moins de 5 s. Séquence complète : [zones-securite.md](zones-securite.md#5-séquence-us3-de-bout-en-bout).

Contrat détaillé : [docs/api/troc-api-v1.yaml](../api/troc-api-v1.yaml).

## Points ouverts du sprint 0 : fermés

| Point ouvert (S0) | Décision | ADR |
|---|---|---|
| Consommateur : module interne ou service séparé | Module interne de `troc-service` (`fr.pme.troc.notification`) | [0012](../adr/0012-outbox-et-consommateur-idempotent.md) |
| Front : React ou Thymeleaf | Thymeleaf servi par `troc-service` (H11 confirmée) | [0011](../adr/0011-front-thymeleaf-dans-troc-service.md) |
| Publication fiable : outbox ou après commit | Outbox transactionnelle, relais 500 ms, publisher confirms | [0012](../adr/0012-outbox-et-consommateur-idempotent.md) |

## Incohérences du sprint 2 : traitées

| Incohérence ([sprint 2](../sprints/sprint-2.md), [L2 §8](../securite/L2-cycle-devsecops.md)) | Traitement |
|---|---|
| Exchange `annonces` (ADR-0005) contre `annonces.publiees` (C4) | Nom retenu : `annonces` (topic), clé `annonce.publiee.<categorie>` ; note ajoutée à [ADR-0005](../adr/0005-rabbitmq.md) |
| Keycloak sans base dessinée | Base `keycloak` dédiée, utilisateur distinct, dans le PostgreSQL de Z3 ; instance séparée en cible |
| Flux Loki absent | Loki en Z4 ; collecte par agent sur les nœuds ; Grafana lit Loki (voir [c4-3-deploiement.md](c4-3-deploiement.md)) |
| Ingress NGINX retiré (nouveau) | Traefik ([ADR-0010](../adr/0010-traefik-remplace-ingress-nginx.md)) |
| `/actuator/prometheus` à exposer sans passer par la bordure | Scrape interne Z4 → Z2 sur un **port de gestion dédié 8081** (`management.server.port`, T23), jamais routé par Traefik : l'oubli d'une règle de bordure ne peut pas l'exposer ([zones-securite.md](zones-securite.md)) |
