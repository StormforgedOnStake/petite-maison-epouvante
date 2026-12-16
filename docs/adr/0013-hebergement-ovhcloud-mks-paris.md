# ADR-0013 : Héberger la cible sur OVHcloud Managed Kubernetes (Paris)

- **Statut** : Proposé
- **Date** : 2026-12-16
- **Décideur** : Lead Dev (gate N3) ; rédigé par : agent-archi
- **Tâche** : T09 (impact T24, L10)

## Contexte

Le sujet impose un **hébergement en Europe** (ENF-05) et une sécurité forte. L'[ADR-0007](0007-kubernetes-helm.md)
renvoyait le choix du fournisseur au sprint 3, entre Scaleway Kapsule et OVHcloud. La démo
tourne sur k3d (H4) : la cible est **décrite et chiffrée, pas déployée** en V1.

Critères :

- **Souveraineté** : données dans l'UE, fournisseur non soumis à une loi extraterritoriale
  comme le CLOUD Act (RGPD, confiance des membres).
- **Coût** : petite entreprise ; pas de surcoût fixe inutile.
- **Évolution réglementaire** : si l'entreprise franchit un seuil NIS 2 ou signe avec un client
  exigeant, il faut pouvoir monter en niveau de qualification sans changer de fournisseur
  ([NIS2-applicabilite §2](../securite/NIS2-applicabilite.md)).
- **Compétences** : Kubernetes standard, même manifestes Helm qu'en local.

## Décision

Cible : **OVHcloud Managed Kubernetes Service (MKS), région Paris à 3 zones de disponibilité**,
avec **PostgreSQL managé OVHcloud** (une instance pour `troc`, une instance séparée pour
Keycloak), réseau privé entre le cluster et les bases. Alternative étudiée : Scaleway Kapsule.

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. OVHcloud MKS Paris + PostgreSQL managé (retenue)** | Fournisseur français, données en UE ; entité de droit européen selon le fournisseur (l'exposition au CLOUD Act est un point juridique, analyse hors V1) ; région Paris multi-zones annoncée par le fournisseur ; offre qualifiée SecNumCloud (« SNC Cloud Platform », qualification ANSSI annoncée le 01/09/2026) chez le même fournisseur si une exigence l'impose plus tard | Console et API moins homogènes que les hyperscalers ; services managés moins nombreux |
| B. Scaleway Kapsule (Paris) | Fournisseur français, données en UE ; Kubernetes managé simple ; bonne documentation | Pas d'offre qualifiée SecNumCloud identifiée chez ce fournisseur par la référence du sprint (à revérifier si l'option revient) |
| C. Hyperscaler américain, région UE | Catalogue de services très large | Fournisseur soumis au CLOUD Act : contraire au critère de souveraineté ; coût plus difficile à prévoir |
| D. Rester sur k3d / serveur unique | Coût nul | Pas de haute disponibilité, pas de sauvegarde managée : ne convient pas à une plateforme commerciale |

## Conséquences

- **Zones** : les namespaces sont les mêmes qu'en local (`pme-app`, `pme-donnees`,
  `pme-outillage`), plus `pme-bordure` pour Traefik (déployé par Helm, voir
  [ADR-0010](0010-traefik-remplace-ingress-nginx.md)). PostgreSQL sort du cluster (service
  managé) ; RabbitMQ reste dans `pme-donnees`. Vue détaillée : [c4-3-deploiement.md](../architecture/c4-3-deploiement.md).
- **TLS** : certificats Let's Encrypt (`ClusterIssuer` `letsencrypt-prod`, ACME HTTP-01) pour
  `troc.petitemaisonepouvante.com` et `auth.petitemaisonepouvante.com`.
- **Sauvegardes et continuité** (NIS 2 art. 21 c) : sauvegardes automatiques de l'offre
  PostgreSQL managée, en UE ; export régulier du realm Keycloak ; restauration à tester.
- **Chaîne d'approvisionnement** (NIS 2 art. 21 d) : l'hébergeur est lui-même dans le champ
  NIS 2 (annexe I) ; clauses contractuelles et contrat de sous-traitance RGPD : hors V1.
- **Coût** : à chiffrer en T24 avec le calculateur du fournisseur (nœuds, répartiteur de
  charge, deux instances PostgreSQL, stockage, stockage objet pour les logs). Aucun montant
  n'est engagé en V1.
- **Non vérifié en S3** : la tarification du plan de contrôle MKS (gratuit ou payant selon l'offre et la région) et la liste exacte des zones de la région Paris ; à sourcer sur la page tarifaire OVHcloud en T24 avant toute décision d'achat.
- **À surveiller** : disponibilité
  des services managés dans la région ; réversibilité (manifestes Helm standard, donc
  migration vers B possible).

## Sources

- OVHcloud, qualification SecNumCloud de « SNC Cloud Platform » (01/09/2026) : https://corporate.ovhcloud.com/en/newsroom/news/ovhcloud-obtains-secnumcloud-qualification-snc-cloud-platform/
- Référence commune du sprint 3, décision d'architecture n° 5.
- [NIS2-applicabilite.md](../securite/NIS2-applicabilite.md) §2 (applicabilité, hébergeur dans le champ) et §4 (mesures c, d, h).
- Hypothèse H4 : [T01-cadrage-v1.md](../cadrage/T01-cadrage-v1.md).
