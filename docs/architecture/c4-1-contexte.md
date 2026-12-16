# C4 niveau 1 — Contexte

Périmètre : la plateforme cible, avec en évidence ce que livre la V1 (espace de troc).

```mermaid
C4Context
    title Contexte - Plateforme La Petite Maison de l'Épouvante

    Person(membre, "Membre", "Fan inscrit : dépose et consulte des annonces de troc ou de don")
    Person(moderateur, "Modérateur", "Valide ou refuse les annonces")
    Person(admin, "Administrateur", "Gère les comptes et les rôles")

    Enterprise_Boundary(pme, "La Petite Maison de l'Épouvante") {
        System(plateforme, "Plateforme communautaire", "V1 : espace de troc (annonces, modération, notifications)")
        System_Ext(caisse, "Caisse / stocks magasins", "SI existant, échanges CSV (hors V1)")
    }

    System_Ext(idp, "Keycloak", "Fournisseur d'identité OIDC (hébergé avec la plateforme)")
    System_Ext(mail, "Service d'e-mail transactionnel UE", "Envoi des notifications (cible, hors POC)")
    System_Ext(cloud, "Hébergeur cloud européen", "Kubernetes managé, données en UE")

    Rel(membre, plateforme, "Dépose, recherche des annonces", "HTTPS")
    Rel(moderateur, plateforme, "Modère", "HTTPS")
    Rel(admin, idp, "Administre les rôles", "HTTPS")
    Rel(plateforme, idp, "Délègue l'authentification", "OIDC")
    Rel(plateforme, mail, "Envoie les notifications", "HTTPS / SMTP TLS")
    Rel(plateforme, caisse, "Futur : synchronisation catalogue", "CSV / API")
    Rel(plateforme, cloud, "Est déployée sur")
```

## Hors périmètre V1

Paiement, panier, liseuse, abonnements, recommandation IA, chat temps réel, enchères,
intégration caisse. Ils apparaissent ici pour montrer que l'architecture les accueille sans
refonte (nouveaux services derrière le même Ingress et le même Keycloak).
