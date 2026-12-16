# C4 — Vue déploiement (local k3d et cible OVHcloud)

- **Statut** : nouveau en S3 (T09) ; décisions liées à l'état « Proposé » ([ADR-0010](../adr/0010-traefik-remplace-ingress-nginx.md), [ADR-0013](../adr/0013-hebergement-ovhcloud-mks-paris.md))
- **Règle** : une zone de sécurité = un namespace Kubernetes, marqué par le label `pme.fr/zone`.
  Les NetworkPolicies s'appuient sur ce label et sur le nom du namespace.

## Namespaces et zones

| Zone | Namespace local | Namespace cible | Contenu |
|---|---|---|---|
| Z0 Internet | — | — | Navigateurs |
| Z1 Bordure | `kube-system` (Traefik installé par k3s) | `pme-bordure` | Traefik, terminaison TLS |
| Z2 Applicative | `pme-app` | `pme-app` | `troc-service`, Keycloak |
| Z3 Données | `pme-donnees` | `pme-donnees` (RabbitMQ) + PostgreSQL managé hors cluster | PostgreSQL (bases `troc`, `keycloak`), RabbitMQ |
| Z4 Outillage | `pme-outillage` | `pme-outillage` | Prometheus, Grafana, Loki, agent de collecte des logs |
| Gestion | `cert-manager` | `cert-manager` | cert-manager |

Pourquoi Traefik est dans `kube-system` en local : k3s l'y installe d'office. Le déplacer
coûterait une réinstallation sans gain pour une démo. En cible, il a son propre namespace
`pme-bordure`, pour que Z1 ait ses propres NetworkPolicies.

## Vue locale (démo, k3d)

Versions : k3d v5.9.0, image `rancher/k3s:v1.37.3-k3s1`, kubectl v1.37.4, cert-manager v1.21.3.
Cluster `pme-t10` (bac à sable T10) : 1 serveur + 1 agent. Ports hôte liés à `127.0.0.1` :
443 vers 443, 80 vers 80 (80 redirige vers 443).

```mermaid
flowchart LR
    subgraph Z0["Z0 Internet : poste du développeur"]
        nav["Navigateur<br/>CA locale pme-ca importée"]
        dev["kubectl<br/>port-forward"]
    end

    subgraph hote["Machine hôte : Docker"]
        lb["Ports publiés sur server-0<br/>127.0.0.1:443 et :80 (ServiceLB k3s)"]
        subgraph cluster["Cluster k3d pme-t10 : k3s v1.37.3, 1 serveur + 1 agent"]
            subgraph ks["kube-system = Z1 Bordure"]
                traefik["Traefik<br/>TLSOption TLS 1.2 min<br/>Middleware HSTS et en-têtes"]
                dns["CoreDNS :53"]
            end
            subgraph cmns["cert-manager"]
                cm["cert-manager<br/>pme-selfsigned, pme-ca, pme-ca-issuer"]
            end
            subgraph app["pme-app = Z2 Applicative"]
                troc["troc-service :8080<br/>web + /api/v1 + relais + consommateur"]
                kc["Keycloak 26.8.3 :8080"]
            end
            subgraph donnees["pme-donnees = Z3 Données"]
                pg[("PostgreSQL 17 :5432<br/>bases troc et keycloak")]
                mq[["RabbitMQ 4.4.2 :5672<br/>vhost pme"]]
            end
            subgraph outil["pme-outillage = Z4 Outillage"]
                prom["Prometheus :9090"]
                loki["Loki :3100"]
                graf["Grafana :3000"]
                agent["Agent de collecte<br/>lit les logs des nœuds"]
            end
        end
    end

    nav -- "HTTPS 443<br/>troc.pme.localhost, auth.pme.localhost" --> lb
    lb --> traefik
    traefik -- "HTTP 8080" --> troc
    traefik -- "HTTP 8080" --> kc
    troc -- "HTTP 8080 : JWKS, jeton" --> kc
    troc -- "5432" --> pg
    kc -- "5432" --> pg
    troc -- "AMQP 5672" --> mq
    prom -- "8081 /actuator/prometheus (T23)" --> troc
    agent -- "3100" --> loki
    graf --> prom
    graf --> loki
    cm -. "Secrets TLS" .-> traefik
    dev -. "API Kubernetes : Grafana, console RabbitMQ" .-> outil
```

Particularités locales :

- `*.localhost` résout vers 127.0.0.1 ; aucun DNS à configurer.
- `rabbitmq.pme.localhost` n'est **pas** exposé : la console RabbitMQ, Grafana et Prometheus
  s'ouvrent seulement par `kubectl port-forward` (authentification par le kubeconfig).
- Le contrôleur de NetworkPolicy intégré à k3s (kube-router) applique bien les NetworkPolicies :
  la démo peut prouver qu'un flux interdit est bloqué.
- Les Secrets sont chiffrés au repos dans le plan de contrôle (`--secrets-encryption`, T10).
- Les mots de passe (bases, RabbitMQ, comptes de test Keycloak) sont générés par script ou lus
  dans `.env` (ignoré par Git), jamais écrits dans le dépôt.

## Vue cible (OVHcloud Managed Kubernetes, Paris)

Décrite et chiffrée, **non déployée en V1** (H4). Noms d'hôtes :
`troc.petitemaisonepouvante.com` et `auth.petitemaisonepouvante.com`.

```mermaid
flowchart LR
    subgraph Z0["Z0 Internet"]
        nav["Navigateur"]
        le["Let's Encrypt<br/>ACME HTTP-01"]
        reg["Registre d'images<br/>à choisir, T24"]
    end

    subgraph ovh["OVHcloud, région Paris, 3 zones de disponibilité"]
        olb["Load Balancer public<br/>443 et 80"]
        subgraph mks["Cluster MKS : pool de nœuds réparti sur 3 zones"]
            subgraph bord["pme-bordure = Z1 Bordure"]
                traefik["Traefik, chart Helm<br/>TLS 1.2 min, HSTS"]
            end
            subgraph cmns["cert-manager"]
                cm["cert-manager<br/>ClusterIssuer letsencrypt-prod"]
            end
            subgraph app["pme-app = Z2 Applicative"]
                troc["troc-service<br/>répliques, HPA T24"]
                kc["Keycloak"]
            end
            subgraph donnees["pme-donnees = Z3 Données"]
                mq[["RabbitMQ<br/>file quorum"]]
            end
            subgraph outil["pme-outillage = Z4 Outillage"]
                obs["Prometheus, Grafana, Loki, agent"]
            end
        end
        subgraph prive["Réseau privé = Z3 Données hors cluster"]
            pgt[("PostgreSQL managé<br/>base troc")]
            pgk[("PostgreSQL managé<br/>base keycloak")]
        end
        s3[("Stockage objet<br/>logs Loki, proposition")]
    end

    nav -- "HTTPS 443" --> olb
    olb --> traefik
    traefik -- "8080" --> troc
    traefik -- "8080" --> kc
    troc -- "8080 interne" --> kc
    troc -- "5432 TLS" --> pgt
    kc -- "5432 TLS" --> pgk
    troc -- "AMQP" --> mq
    obs -- "scrape 8080" --> troc
    obs -. "écriture des logs" .-> s3
    cm -- "ACME, HTTPS sortant" --> le
    le -. "défi HTTP-01 sur 80" .-> olb
    reg -. "images par SHA" .-> mks
```

Différences avec le local :

| Sujet | Local | Cible |
|---|---|---|
| Entrée | Ports publiés sur le nœud server-0 (127.0.0.1), sans loadbalancer k3d | Load Balancer public OVHcloud devant le Service Traefik |
| Bordure | `kube-system` | `pme-bordure`, avec ses NetworkPolicies |
| Certificats | CA locale `pme-ca` | `letsencrypt-prod` (ACME HTTP-01) |
| PostgreSQL | Pod dans `pme-donnees`, une instance, deux bases | Deux instances managées (troc, keycloak), réseau privé, TLS, accès limité aux IP du cluster, sauvegardes du fournisseur |
| Chiffrement Z2 → Z3 | Clair dans le cluster (risque accepté V1) | TLS vers PostgreSQL ; AMQP sur TLS (port 5671) à prévoir en T24 |
| Comptes Keycloak | Realm de bac à sable, client `troc-tests` autorisé | Client `troc-tests` interdit ; OTP obligatoire pour `moderateur` et `admin` |
| Disponibilité | Aucune (démo) | Nœuds sur 3 zones ; haute disponibilité complète hors V1 (T01) |

## Flux autorisés

La matrice complète (source, destination, port, protocole, authentification, chiffrement,
NetworkPolicy) est dans [zones-securite.md](zones-securite.md#3-matrice-des-flux). Principe :
**tout est refusé par défaut** dans chaque namespace `pme-*`, puis chaque flux de la matrice est
ouvert explicitement.
