# C4 niveau 1 — Contexte

- **Statut** : consolidé en S3 (T09), ADR liés à l'état « Proposé »
- **Périmètre** : la plateforme cible, avec en évidence ce que livre la V1 (espace de troc).

## Diagramme

Les cadres montrent les zones de sécurité : **Z0 Internet** (non fiable) et l'**hébergement UE**
qui contient les zones Z1 à Z4 (détaillées au [niveau 2](c4-2-conteneurs.md)). Les systèmes
externes sont hors de nos zones.

```mermaid
C4Context
    title Contexte - Plateforme La Petite Maison de l'Épouvante (V1 : espace de troc)

    Boundary(z0, "Z0 Internet (non fiable)") {
        Person(membre, "Membre", "Fan inscrit : dépose, consulte, suit des catégories")
        Person(moderateur, "Modérateur", "Membre qui valide ou refuse les annonces (OTP en cible)")
        Person(admin, "Administrateur", "Gère les comptes et les rôles (OTP en cible)")
    }

    Enterprise_Boundary(heb, "Hébergement UE : k3d en démo, OVHcloud MKS Paris en cible (zones Z1 à Z4)") {
        System(plateforme, "Plateforme communautaire", "V1 : espace de troc (annonces, modération, notifications in-app)")
        System(idp, "Keycloak", "Fournisseur d'identité OIDC, realm pme, auto-hébergé en Z2")
    }

    System_Ext(caisse, "Caisse et stocks des magasins", "SI existant, échanges CSV (hors V1)")
    System_Ext(mail, "E-mail transactionnel UE", "Notifications par e-mail (hors V1, H7)")
    System_Ext(gh, "GitHub", "Code, CI, scans ; ne reçoit que du code et des données fictives")
    System_Ext(acme, "Let's Encrypt", "Certificats TLS de la cible (ACME HTTP-01)")

    Rel(membre, plateforme, "Dépose, consulte, suit des catégories", "HTTPS 443")
    Rel(moderateur, plateforme, "Modère", "HTTPS 443")
    Rel(membre, idp, "Se connecte", "HTTPS 443, OIDC")
    Rel(admin, idp, "Administre les rôles (console non exposée publiquement en cible)", "HTTPS via port-forward")
    Rel(plateforme, idp, "Délègue l'authentification, valide les JWT", "OIDC")
    Rel(gh, plateforme, "Livre l'image par SHA (S6)", "Helm")
    Rel(acme, plateforme, "Délivre les certificats", "ACME")
    Rel(plateforme, mail, "Futur : e-mails", "SMTP TLS")
    Rel(plateforme, caisse, "Futur : catalogue", "CSV ou API")
```

## Lecture

| Élément | Rôle | Zone | Décision |
|---|---|---|---|
| Membre, modérateur, administrateur | Utilisateurs, tous sur Internet | Z0 | Rôles `membre`, `moderateur`, `admin` (H5, [ADR-0006](../adr/0006-keycloak.md)) |
| Plateforme communautaire | En V1 : `troc-service` (API + front Thymeleaf) et ses données | Z1 à Z4 | [ADR-0011](../adr/0011-front-thymeleaf-dans-troc-service.md) |
| Keycloak | Identité, rôles, MFA ; dans notre hébergement, pas un service tiers | Z2 (base en Z3) | [ADR-0006](../adr/0006-keycloak.md) |
| Hébergement UE | Démo k3d locale ; cible OVHcloud MKS Paris | — | [ADR-0013](../adr/0013-hebergement-ovhcloud-mks-paris.md) |
| GitHub | Chaîne d'approvisionnement logicielle (hors UE, aucune donnée réelle) | Externe | [ADR-0008](../adr/0008-ci-github-actions.md) |
| Let's Encrypt | Autorité de certification publique, cible seulement | Externe | [zones-securite.md](zones-securite.md) |

Changement par rapport au sprint 0 : Keycloak n'est plus dessiné comme système externe. Il est
auto-hébergé dans nos zones (Z2), avec sa propre base en Z3.

## Hors périmètre V1

Paiement, panier, liseuse, abonnements, recommandation IA, chat temps réel, enchères,
intégration caisse, e-mail. Ils apparaissent ici pour montrer que l'architecture les accueille
sans refonte : nouveaux services derrière la même bordure Traefik, le même Keycloak et les
mêmes zones.
