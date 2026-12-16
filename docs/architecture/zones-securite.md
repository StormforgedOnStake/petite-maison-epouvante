# Zones de sécurité, flux autorisés et NIS 2

- **Tâche** : T09 (issue #15) — niveau N3
- **Statut** : proposé, gate N3 du Lead Dev
- **Sert à** : écrire les NetworkPolicies (T10 bac à sable, T24 chart), préparer l'audit (T27)
  et répondre au jury sur « qui parle à qui, comment, et pourquoi c'est sûr ».

## 1. Principe

Une **zone** regroupe des composants qui ont le même niveau de confiance. Une zone = un
namespace Kubernetes (label `pme.fr/zone`). Entre zones :

1. **tout est refusé par défaut** (NetworkPolicy `deny-all` en entrée et en sortie dans chaque
   namespace `pme-*`) ;
2. chaque flux utile est **ouvert explicitement** (matrice du §3) ;
3. un flux qui n'est pas dans la matrice est un **défaut**, même s'il « marche ».

```mermaid
flowchart LR
    subgraph Z0["Z0 Internet : non fiable"]
        nav["Navigateurs"]
    end
    subgraph Z1["Z1 Bordure : kube-system local, pme-bordure cible"]
        traefik["Traefik"]
    end
    subgraph Z2["Z2 Applicative : pme-app"]
        troc["troc-service"]
        kc["Keycloak"]
    end
    subgraph Z3["Z3 Données : pme-donnees"]
        pg[("PostgreSQL")]
        mq[["RabbitMQ"]]
    end
    subgraph Z4["Z4 Outillage : pme-outillage"]
        obs["Prometheus, Grafana, Loki"]
    end

    nav -- "F01 HTTPS 443" --> traefik
    traefik -- "F03 8080" --> troc
    traefik -- "F04 8080" --> kc
    troc -- "F05 8080" --> kc
    troc -- "F06 5432" --> pg
    kc -- "F07 5432" --> pg
    troc -- "F08 5672" --> mq
    obs -- "F09 8081 scrape" --> troc
    nav -- "interdit : Z0 vers Z2 en direct" --x troc
    troc -- "interdit : pas de sortie Internet" --x nav
```

## 2. Tableau des zones

| Zone | Namespace | Contenu | Niveau de confiance | Règle d'entrée |
|---|---|---|---|---|
| Z0 Internet | — | Navigateurs | Aucun | — |
| Z1 Bordure | `kube-system` (local), `pme-bordure` (cible) | Traefik | Exposé | 443 (TLS 1.2 min) et 80 (redirection) depuis Internet |
| Z2 Applicative | `pme-app` | `troc-service`, Keycloak | Interne | Depuis Z1 sur 8080 ; scrape depuis Z4 ; JWT ou session vérifiés par l'application |
| Z3 Données | `pme-donnees` (+ PostgreSQL managé en cible) | PostgreSQL, RabbitMQ | Sensible | Depuis Z2 seulement, 5432 et 5672, identifiants par Secret |
| Z4 Outillage | `pme-outillage` | Prometheus, Grafana, Loki, agent de logs | Interne, accès humain | Aucune entrée depuis Z0 ; accès par `kubectl port-forward` |
| Gestion | `cert-manager` | cert-manager | Plan de gestion | Aucune entrée réseau ; parle à l'API Kubernetes et, en cible, à Let's Encrypt |

## 3. Matrice des flux

Légende chiffrement : « local / cible ». « NP » = NetworkPolicy à écrire (namespace de la
règle entre parenthèses). Tous les namespaces `pme-*` ont en plus une sortie vers CoreDNS.

| # | Source | Destination | Port | Protocole | Authentification | Chiffrement | NetworkPolicy |
|---|---|---|---|---|---|---|---|
| F01 | Navigateur (Z0) | Traefik (Z1) | 443/TCP | HTTPS | Aucune à la bordure (vérifiée en Z2) | TLS 1.2 min : CA locale `pme-ca` / Let's Encrypt | Local : ports publiés directement sur le nœud server-0 (pas de loadbalancer k3d), ServiceLB de k3s vers Traefik. Cible : NP entrée `pme-bordure` depuis toute source sur 443 |
| F02 | Navigateur (Z0) | Traefik (Z1) | 80/TCP | HTTP | Aucune | Aucun : redirection vers 443 seulement | Idem F01, port 80 |
| F03 | Traefik (Z1) | `troc-service` (Z2) | 8080/TCP | HTTP | Cookie de session (web) ou bearer JWT (`/api`), vérifiés par `troc-service` | Clair dans le cluster (TLS terminé en Z1, risque accepté V1, à écrire en L10) | NP entrée (`pme-app`) depuis le namespace de Traefik, pods Traefik, port 8080 |
| F04 | Traefik (Z1) | Keycloak (Z2) | 8080/TCP | HTTP | Formulaire Keycloak (mot de passe, OTP pour `moderateur` et `admin` en cible) | Idem F03 | Idem F03, pods Keycloak |
| F05 | `troc-service` (Z2) | Keycloak (Z2) | 8080/TCP | HTTP | Secret du client `troc-web` (échange du code) ; JWKS public | Clair, même namespace | NP sortie et entrée dans `pme-app`, pods `troc-service` vers pods Keycloak, port 8080 |
| F06 | `troc-service` (Z2) | PostgreSQL, base `troc` (Z3) | 5432/TCP | PostgreSQL | Utilisateur `troc`, mot de passe en Secret, droits sur la base `troc` seulement | Clair / TLS `verify-full` | NP sortie (`pme-app`) vers `pme-donnees` 5432 ; NP entrée (`pme-donnees`) depuis `pme-app` 5432. Cible : sortie vers le CIDR du réseau privé |
| F07 | Keycloak (Z2) | PostgreSQL, base `keycloak` (Z3) | 5432/TCP | PostgreSQL | Utilisateur `keycloak`, distinct de `troc` | Clair / TLS `verify-full` (instance séparée) | Idem F06 |
| F08 | `troc-service` (Z2) | RabbitMQ (Z3) | 5672/TCP | AMQP 0-9-1 | Utilisateur `troc`, limité au vhost `pme` | Clair / AMQP sur TLS (5671) à prévoir en T24 | NP sortie (`pme-app`) vers `pme-donnees` 5672 ; NP entrée (`pme-donnees`) depuis `pme-app` 5672 |
| F09 | Prometheus (Z4) | `troc-service` (Z2) | 8081/TCP (port de gestion dédié, T23) | HTTP `/actuator/prometheus` | Aucune (point non routé en bordure, seul Z4 l'atteint) | Clair | NP sortie (`pme-outillage`) vers `pme-app` 8081 ; NP entrée (`pme-app`) depuis `pme-outillage` 8081. **Non ouvert en S3** : ni dépendance Prometheus ni port de gestion à ce jour |
| F10 | Agent de logs (Z4) | Loki (Z4) | 3100/TCP | HTTP (push) | Aucune en V1 (même namespace) | Clair | NP dans `pme-outillage`. L'agent lit les fichiers de logs du nœud en lecture seule : **aucun flux réseau depuis Z2** |
| F11 | Grafana (Z4) | Prometheus, Loki (Z4) | 9090, 3100/TCP | HTTP | Aucune en V1 (même namespace) ; Grafana exige une connexion | Clair | NP dans `pme-outillage` |
| F12 | Tous les pods `pme-*` | CoreDNS (`kube-system`) | 53/UDP et TCP | DNS | — | — | NP sortie dans chaque namespace `pme-*` |
| F13 | Administrateur | Grafana, console RabbitMQ (15672), console Keycloak | via 6443 | `kubectl port-forward` par l'API Kubernetes | kubeconfig (RBAC) + connexion à l'outil | TLS de l'API Kubernetes | Aucune NP : le port-forward passe par le kubelet. Aucune de ces consoles n'est routée par Traefik |
| F14 | cert-manager | Let's Encrypt (Z0), cible seulement | 443/TCP | HTTPS ACME | Clé du compte ACME (Secret) | TLS | Namespace `cert-manager` hors politique `pme-*` |
| F15 | Let's Encrypt (Z0) | Traefik (Z1) puis solveur HTTP-01 | 80/TCP puis 8089/TCP | HTTP | Jeton de défi | Aucun (défi public) | Cible : NP entrée vers le pod solveur, dans le namespace du `Certificate` |

**Flux explicitement interdits** (refusés par `deny-all`, à tester en démo) :

- Z0 vers Z2, Z3 ou Z4 directement (seul Z1 est exposé) ;
- toute sortie vers Internet depuis Z2 et Z3 (pas de SMTP en V1, H7) ;
- Z2 vers Z4 (les logs sont lus sur le nœud, les métriques sont tirées par Z4) ;
- Z3 vers toute autre zone (Z3 ne fait que répondre) ;
- Z1 vers Z3 (la bordure ne voit jamais les données).

Flux possibles plus tard, **non ouverts en V1** : scrape de RabbitMQ (15692) et de Keycloak
(port de gestion 9000) par Prometheus, à décider en T23.

## 4. Contrôles par zone

| Zone | Contrôles | Où c'est fait |
|---|---|---|
| Z1 Bordure | `TLSOption` TLS 1.2 minimum ; `Middleware` HSTS, `X-Content-Type-Options`, `X-Frame-Options` ou CSP `frame-ancestors`, `Referrer-Policy` ; redirection 80 vers 443 ; seuls les hôtes `troc.*` et `auth.*` sont routés ; chemin `/actuator` **bloqué** en bordure ; tableau de bord Traefik non exposé ; limitation de débit sur `/api` (`Middleware` `rateLimit`) | T10 (bac à sable), T24 ; [ADR-0010](../adr/0010-traefik-remplace-ingress-nginx.md) |
| Z2 `troc-service` | JWT vérifié (signature, `exp`, `iss`, `aud` = `troc-service`) ; rôles `realm_access.roles` ; 404 plutôt que 403 ; pas d'auto-modération ; validation des entrées (Bean Validation) ; session web `HttpOnly`, `Secure`, `SameSite=Lax`, CSRF ; échappement Thymeleaf ; erreurs RFC 9457 sans trace technique ; Actuator limité | T11, T17 à T19 ; [contrat API](../api/troc-api-v1.yaml) ; [ADR-0011](../adr/0011-front-thymeleaf-dans-troc-service.md) |
| Z2 Keycloak | Détection de force brute ; mots de passe de 12 caractères minimum ; `sslRequired: external` ; jeton d'accès 5 min ; OTP obligatoire pour `moderateur` et `admin` en cible ; client `troc-tests` interdit en cible ; events d'audit activés ; console d'administration non exposée publiquement en cible | T11 ; [ADR-0006](../adr/0006-keycloak.md) |
| Z2 commun | `securityContext` : non-root, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]`, système de fichiers en lecture seule ; ServiceAccount sans jeton monté ; Secrets Kubernetes chiffrés au repos | T10, T24 ; [L2 §3.6](../securite/L2-cycle-devsecops.md) |
| Z3 Données | Aucune exposition hors cluster (local) ; utilisateurs distincts par base, sans droit superutilisateur ; vhost `pme` dédié ; volumes persistants ; cible : PostgreSQL managé, réseau privé, TLS, liste d'IP autorisées, sauvegardes chiffrées en UE | T10, T12, T24 ; [ADR-0013](../adr/0013-hebergement-ovhcloud-mks-paris.md) |
| Z4 Outillage | Accès humain par port-forward seulement ; Grafana avec compte nominatif ; logs sans mot de passe, jeton ni e-mail ; rétention : 1 an pour l'audit, courte pour le reste (30 jours proposés) | T23 |

## 5. Séquence US3 de bout en bout

De la décision du modérateur à la notification du membre abonné, avec l'outbox
([ADR-0012](../adr/0012-outbox-et-consommateur-idempotent.md)). Budget : moins de 5 s entre la
réponse 200 de la modération et la présence de la notification dans l'API.

```mermaid
sequenceDiagram
    autonumber
    box Z0 Internet
        actor Mod as Modérateur nadia_mod
    end
    box Z1 Bordure
        participant T as Traefik
    end
    box Z2 Applicative - troc-service
        participant API as API /api/v1
        participant R as Relais outbox
        participant C as Consommateur
    end
    box Z3 Données
        participant DB as PostgreSQL base troc
        participant MQ as RabbitMQ vhost pme
    end
    box Z0 Internet, autre poste
        actor M as Membre abonné marc_b
    end

    Mod->>T: POST /api/v1/annonces/id/moderation, decision VALIDER, HTTPS + Bearer JWT
    T->>API: HTTP 8080, TLS terminé en Z1
    Note over API: Vérifie JWT (iss, aud, exp), rôle moderateur, corps, annonce visible, pas l'auteur
    API->>DB: BEGIN
    API->>DB: UPDATE annonce statut PUBLIEE si EN_ATTENTE et version attendue
    alt version changée ou statut final
        API->>DB: ROLLBACK
        API-->>Mod: 409 problem+json annonce-deja-moderee
    else transition acceptée
        API->>DB: INSERT journal de modération (qui, quand, décision)
        API->>DB: INSERT evenement_sortant AnnoncePubliee
        API->>DB: COMMIT
        API-->>T: 200 Annonce PUBLIEE
        T-->>Mod: 200 HTTPS
    end

    loop toutes les 500 ms, dans chaque réplique
        R->>DB: SELECT lignes non publiées FOR UPDATE SKIP LOCKED
        R->>MQ: publish exchange annonces, clé annonce.publiee.figurines, message_id = evenementId
        MQ-->>R: confirm (accusé du courtier)
        R->>DB: marquer la ligne publiée, COMMIT
    end
    Note over R,MQ: Arrêt entre confirm et marquage : message republié, le consommateur le déduplique

    MQ->>C: livraison depuis troc.notifications (liée à annonce.publiee.#)
    C->>DB: relit l'annonce (titre, auteur) par annonceId, puis membres abonnés à FIGURINES sauf l'auteur
    C->>DB: INSERT notification par membre, ignorée si (membre, annonce) existe déjà
    alt traitement réussi
        C-->>MQ: ack
    else erreur
        C-->>MQ: nack, nouvelle livraison
        Note over MQ: Après 4 livraisons (1 + 3 remises, x-delivery-limit 3) : annonces.dlx puis troc.notifications.dlq, alerte T23
    end

    M->>T: GET /api/v1/membres/moi/notifications, Bearer JWT
    T->>API: HTTP 8080
    API->>DB: notifications où membre = sub du jeton
    API-->>M: 200, notification FIGURINES non lue
```

Ce qu'il faut savoir expliquer :

- **Pourquoi l'outbox** : l'annonce et l'événement sont écrits dans la **même transaction**.
  Si le pod s'arrête après le commit, la ligne attend en base et le relais la publiera au
  redémarrage. Aucun événement n'est perdu entre la base et RabbitMQ (un message envoyé en DLQ y reste 30 jours : il doit être traité dans ce délai, alerte T23).
- **Pourquoi des doublons sont possibles** : si le relais s'arrête entre l'accusé de RabbitMQ
  et le marquage en base, il republie. C'est la livraison « au moins une fois ».
- **Pourquoi ce n'est pas grave** : la contrainte d'unicité `(membre, annonce)` rend le
  consommateur **idempotent** (scénario US3-12).
- **Minimisation (RGPD, L5 §6)** : le message ne contient que des identifiants techniques, la
  catégorie, le type et la date ; ni titre (texte libre), ni auteur, ni e-mail. Le consommateur
  tourne dans le même déployable et relit le titre et l'auteur en base à partir de `annonceId`
  ([schéma](../api/evenements/annonce-publiee.schema.json)). Correction issue de la revue
  contradictoire N3 : une première version portait `titre` et `auteurId` (le `sub`, donnée
  pseudonymisée donc personnelle).

## 6. NIS 2 : mesures de l'article 21 → composants de l'architecture

L'applicabilité de NIS 2 et la correspondance complète des dix mesures sont dans
[NIS2-applicabilite.md](../securite/NIS2-applicabilite.md) (§2 conclusion, §4 mesures,
§5 notification), qui **fait foi**. Rappel en une phrase : l'entreprise est probablement hors
champ aujourd'hui, mais le projet s'aligne volontairement sur l'article 21 (ENF-16, risque R11).
Cette section dit seulement **ce que l'architecture apporte** à chaque mesure.

| Mesure art. 21 (NIS2 §4) | Apport de l'architecture | Composant | État |
|---|---|---|---|
| a. Analyse des risques, politiques | Zones, matrice des flux, flux interdits : base du STRIDE par story | Ce document, C4 | En place (S3) |
| b. Gestion des incidents | Journalisation et détection (voir ci-dessous) | Loki, Prometheus, Grafana, journal de modération | Prévu S5 (T18), S6 (T23) |
| c. Continuité, sauvegardes | Sauvegardes managées, outbox, files quorum, nœuds sur 3 zones | PostgreSQL managé, RabbitMQ, MKS | Décrit en cible ([ADR-0013](../adr/0013-hebergement-ovhcloud-mks-paris.md)) |
| d. Chaîne d'approvisionnement | Versions et images épinglées, images officielles, hébergeur UE | Dependabot, Trivy (T16), [ADR-0013](../adr/0013-hebergement-ovhcloud-mks-paris.md) | Épinglage en place (S3) ; scans prévus S5 (T16) |
| e. Développement sécurisé, vulnérabilités | CI bloquante (NIS2 §4 e, fait foi) ; côté architecture : contrat d'API figé avant le code, codes d'erreur sûrs, retrait d'un composant qui ne reçoit plus de correctifs (Ingress NGINX → Traefik) | [ADR-0014](../adr/0014-contrat-api-design-first.md), [ADR-0010](../adr/0010-traefik-remplace-ingress-nginx.md) | Contrat et remplacement de la bordure faits en S3 ; scans S5 (T16) |
| f. Évaluation de l'efficacité | Flux interdits testables en démo ; alertes mesurables | NetworkPolicies, Grafana | Prévu S6 (T23, T24), audit S7 (T27) |
| g. Cyberhygiène, formation | — (organisationnel) | — | Voir NIS2 §4 |
| h. Cryptographie | TLS en bordure, JWT signés, Secrets chiffrés, TLS vers les bases en cible | Traefik, cert-manager, Keycloak, k3s | Prévu S3 (T10, T11), S6 (T24) |
| i. Contrôle d'accès, gestion des actifs | Rôles, moindre privilège réseau et base, inventaire des conteneurs (tableau du C4 niveau 2) | Keycloak, NetworkPolicies, utilisateurs de base distincts | Prévu S3 (T11), S6 (T24) |
| j. MFA, communications sécurisées | OTP pour `moderateur` et `admin`, OIDC, TLS | Keycloak, Traefik | OIDC et TLS en place (S3) ; OTP **non configuré en bac à sable**, à activer avant la mise en production (T24) |

### Journalisation

- Logs applicatifs de `troc-service` et de Keycloak écrits sur la sortie standard, collectés sur
  les nœuds par un agent de Z4 et stockés dans **Loki** (Z4). Pseudonyme ou `sub`, jamais de mot
  de passe, de jeton ni d'e-mail en clair.
- **Audit** conservé **1 an** : events Keycloak (connexions, échecs, actions d'administration)
  et décisions de modération (table du journal de modération en base, plus log structuré). La
  table `evenement_sortant` trace aussi les événements émis.
- Horodatage en UTC, horloge des nœuds synchronisée : indispensable pour dater un incident.

### Détection

- Règles d'alerte Prometheus et Grafana (T23) : pics de 401 et 403, taux de 5xx, DLQ
  `troc.notifications.dlq` non vide, outbox en retard (plus vieille ligne non publiée de plus
  de 5 s), échecs de connexion Keycloak et comptes bloqués par la détection de force brute.
- Outil d'alerte : Grafana seul ou Alertmanager (hors stack, ADR) : point ouvert de L2.

### Notification 24 h / 72 h / 1 mois

La procédure est décrite dans [NIS2-applicabilite §5](../securite/NIS2-applicabilite.md)
(hors V1). L'architecture fournit ce dont elle a besoin :

- **l'heure de détection** (horodatage de l'alerte Grafana) : le délai de 24 h court à partir de là ;
- **les éléments de l'alerte précoce et de la notification à 72 h** : logs et audit sur 1 an,
  journal de modération, matrice des flux pour évaluer l'étendue (quelle zone est touchée,
  quelles données sont joignables depuis elle) ;
- **le rapport final à 1 mois** : chronologie reconstituée depuis Loki et le journal d'audit.

Une fuite de données personnelles déclenche aussi la notification RGPD à la CNIL sous 72 h,
déjà applicable.

### Continuité et sauvegardes

- Cible : sauvegardes automatiques des deux instances PostgreSQL managées (en UE) ; export
  régulier du realm Keycloak ; files RabbitMQ quorum et durables ; nœuds répartis sur 3 zones.
- Aucun événement perdu en cas d'arrêt d'un pod grâce à l'outbox ([ADR-0012](../adr/0012-outbox-et-consommateur-idempotent.md)).
- Reconstruction du cluster par les charts Helm versionnés (ENF-13).
- Local : aucune sauvegarde (données fictives, démo). Plan de continuité et gestion de crise :
  hors V1 (NIS2 §4).

### Chaîne d'approvisionnement

- Versions épinglées, jamais `latest` : k3s `v1.37.3-k3s1`, cert-manager v1.21.3, Keycloak
  26.8.3, RabbitMQ 4.4.2, PostgreSQL 17, Spring Boot 4.2.0. Images officielles.
- Exemple concret : Ingress NGINX, retiré et sans correctifs, est remplacé par Traefik
  ([ADR-0010](../adr/0010-traefik-remplace-ingress-nginx.md)).
- Hébergeur français, lui-même dans le champ NIS 2 ; GitHub (hors UE) ne reçoit que du code et
  des données fictives. Dependabot en place ; Trivy en S5 ; SBOM et signature : propositions, ADR requise.

### Cryptographie

- Z0 → Z1 : TLS 1.2 minimum, HSTS ; certificats par cert-manager.
- Jetons JWT signés par Keycloak, vérifiés par `troc-service` (JWKS).
- Secrets Kubernetes chiffrés au repos (`--secrets-encryption`).
- Cible : TLS vers PostgreSQL managé, AMQP sur TLS à prévoir.
- **Risque accepté V1** : trafic en clair à l'intérieur du cluster (Z1 → Z2, Z2 → Z3 en local).
  Chiffrement de bout en bout (mTLS, maillage de services) : hors V1, à écrire en L10.

### Contrôle d'accès et MFA

- Keycloak : rôles `membre`, `moderateur`, `admin` ; **OTP obligatoire pour `moderateur` et
  `admin` en cible** ; détection de force brute ; mot de passe de 12 caractères minimum ;
  jeton d'accès de 5 min.
- Séparation des rôles : un modérateur ne modère pas sa propre annonce (403).
- Réseau : refus par défaut entre zones ; base de données et courtier joignables depuis Z2 seulement.
- Données : un utilisateur PostgreSQL par base, un utilisateur RabbitMQ limité au vhost `pme`.
- Administration : consoles (Keycloak, RabbitMQ, Grafana) jamais routées par la bordure en
  cible ; accès par `kubectl port-forward` sous RBAC.

## 7. Points de vigilance pour T10, T11, T23, T24

1. **F05** (`troc-service` vers Keycloak dans `pme-app`) n'est pas dans la liste courte de la
   référence du sprint : sans cette règle, `deny-all` casse la connexion web et la récupération
   des clés JWKS. Côté Spring, utiliser l'URL interne de Keycloak pour le JWKS et le jeton,
   tout en vérifiant `iss` = URL publique.
2. **Traefik en `kube-system` (local)** : la NP d'entrée de `pme-app` doit cibler ce namespace
   et les pods Traefik, pas tout `kube-system`.
3. **`/actuator`** : un `Ingress` qui route `/` sur `troc.*` expose aussi `/actuator`. Il faut le
   bloquer en bordure (par exemple un `Ingress` dédié au chemin `/actuator` avec un `Middleware`
   `ipAllowList` qui refuse tout client externe), ou sortir Actuator sur un port de gestion.
4. **Sondes kubelet** : vérifier que kube-router laisse passer les sondes liveness et readiness
   malgré `deny-all`.
5. **Solveur HTTP-01** (cible) : il tourne dans le namespace du `Certificate` ; prévoir la NP
   d'entrée correspondante.
