# L5 — Exigences fonctionnelles et non fonctionnelles de la plateforme

- **Tâche** : T07 (issue #13) — niveau N2 (score 3/8 : incertitude 1, composants 0, sécurité 1, coût d'erreur 1)
- **Compétence évaluée** : C8 (consigne 1.2.1 « Reformulez les exigences fonctionnelles que doit satisfaire l'application »)
- **Périmètre** : [T01-cadrage-v1](../cadrage/T01-cadrage-v1.md) — seul l'espace de troc est codé (POC) ; le reste est décrit, non codé
- **Statut** : proposé, revue N2 (CI verte + revue orchestrateur + lecture du diff par le Lead Dev)

## 1. Lecture du document

Le texte source est le contexte de l'entreprise (fanzine, magasins, festival, collectif Evil Ed).
Chaque exigence a un identifiant `EF-<DOM>-nn`. Les colonnes sont :

- **Source** : citation courte du contexte, ou « ajout justifié » (fonction métier ajoutée, avec sa raison).
- **Priorité** : MoSCoW (M = Must, S = Should, C = Could, W = Won't pour la version visée).
- **Version** : V1 POC (codée), V1 décrite (non codée), V2, V3.
- **Vérification** : un critère en une phrase.

Les user stories détaillées et le Gherkin sont dans le [backlog du troc](L5-backlog-troc.md). Ils reprennent les identifiants EF-TRO.

## 2. Acteurs et contexte fonctionnel

| Acteur | Type | Rôle |
|---|---|---|
| Visiteur | Humain | Internaute non authentifié : lit les news, consulte le catalogue |
| Membre | Humain | Utilisateur authentifié (rôle Keycloak `membre`, hypothèse H5 de T01) : troc, achats, espace dédié |
| Abonné | Humain | Membre avec un abonnement au fanzine actif (papier ou numérique) |
| Modérateur | Humain | Valide ou refuse les annonces (rôle `moderateur`) |
| Administrateur | Humain | Gère comptes, rôles, contenus (rôle `admin`) |
| Gestionnaire magasin/stock | Humain | Tient le stock d'un magasin et les transferts |
| Keycloak | Système externe | Fournisseur d'identité OIDC ([ADR-0006](../adr/0006-keycloak.md)) |
| La Poste | Système externe | Transporteur : expédition et suivi de colis |
| Prestataire de paiement | Système externe | Encaissement en ligne (non choisi, voir §7) |
| Caisse des magasins | Système externe | Ventes en magasin, source des stocks |

```mermaid
flowchart LR
  V[Visiteur] --> EDI[EDI News]
  V --> VEN[VEN Catalogue]
  M[Membre / Abonné] --> MBR[MBR Espace membre]
  M --> TRO[TRO Troc - POC V1]
  M --> CMD[CMD Commande]
  M --> FAN[FAN Fanzine et liseuse]
  M --> ABO[ABO Abonnements]
  M --> CHT[CHT Chat]
  MOD[Modérateur / Admin] --> ADM[ADM Administration]
  ADM --> TRO
  REC[REC Recommandation] --> VEN
  REC --> TRO
  VEN --> CMD
  CMD --> PAY[(Prestataire paiement)]
  CMD --> LP[(La Poste)]
  VEN --> SI[SI Stock et caisse]
  SI --> CAI[(Caisse magasins)]
  MBR --> KC[(Keycloak)]
  FUT[V2 / V3 : ENC, EVE, FES] -.-> M
```

## 3. Exigences fonctionnelles par domaine

### 3.1 Catalogue et vente en ligne (VEN)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-VEN-01 | Le système doit permettre au visiteur de parcourir et rechercher les produits vendus en magasin (figurines, jeux, Blu-ray, BD, goodies) afin de choisir un achat sans se déplacer | « Vente en ligne des produits vendus en magasin » | M | V1 décrite | Une recherche par mot-clé et catégorie renvoie les produits correspondants |
| EF-VEN-02 | Le système doit permettre au visiteur de consulter la fiche d'un produit (description, prix, disponibilité) afin de décider de l'acheter | « Vente en ligne des produits vendus en magasin » | M | V1 décrite | La fiche affiche prix et disponibilité du produit |
| EF-VEN-03 | Le système doit permettre au visiteur d'acheter la gamme de figurines Evil Ed, vendue uniquement sur le site, afin d'accéder à une offre exclusive | « gamme de figurines Evil Ed en exclusivité sur le site » | M | V1 décrite | Les figurines Evil Ed n'apparaissent que sur le site, pas dans l'export vers les caisses |
| EF-VEN-04 | Le système doit permettre au membre de gérer un panier afin de regrouper plusieurs achats | Ajout justifié : prérequis de toute vente en ligne | M | V1 décrite | Ajouter, retirer, changer une quantité met à jour le total |
| EF-VEN-05 | Le système doit permettre au visiteur de voir la disponibilité d'un produit selon le stock afin d'éviter une commande impossible | Ajout justifié : stock propre à chaque magasin | S | V1 décrite | Un produit à stock nul est marqué indisponible |

### 3.2 Paiement et commande (CMD)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-CMD-01 | Le système doit permettre au membre de payer sa commande en ligne afin de finaliser son achat | « plateforme de vente en ligne » ; ajout justifié pour le paiement | M | V1 décrite | Un paiement de test aboutit et la commande passe à « payée » |
| EF-CMD-02 | Le système doit permettre au membre de valider une commande avec adresse et mode de livraison afin de recevoir ses produits | Ajout justifié : transporteur La Poste | M | V1 décrite | La commande validée contient adresse, produits et mode de livraison |
| EF-CMD-03 | Le système doit permettre au membre de suivre l'état de sa commande et de son colis afin de savoir quand il sera livré | « suivi d'achat » ; « transporteur La Poste » | M | V1 décrite | Le statut affiché évolue de « préparée » à « expédiée » puis « livrée » |
| EF-CMD-04 | Le système doit permettre au membre de consulter l'historique de ses achats afin de retrouver une commande passée | « historique des achats » | M | V1 décrite | La liste affiche toutes les commandes du membre, de la plus récente à la plus ancienne |
| EF-CMD-05 | Le système doit permettre au membre de télécharger une facture afin de justifier son achat | Ajout justifié : obligation commerciale | S | V1 décrite | Une commande payée expose une facture PDF |

### 3.3 Fanzine numérique et liseuse (FAN)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-FAN-01 | Le système doit permettre au membre d'acheter un numéro digitalisé du fanzine afin de le lire en ligne | « Vente de numéros digitalisés du fanzine » | M | V1 décrite | Après paiement, le numéro apparaît dans la bibliothèque du membre |
| EF-FAN-02 | Le système doit permettre au membre de lire ses numéros dans une liseuse intégrée à son espace afin de ne pas installer d'application | « lisibles dans une liseuse intégrée à l'espace de l'utilisateur authentifié » | M | V1 décrite | Un numéro acheté s'ouvre page par page dans l'espace membre |
| EF-FAN-03 | Le système doit refuser l'accès à un numéro non acheté ou non inclus dans un abonnement afin de protéger les ventes | Ajout justifié : plateforme commerciale | M | V1 décrite | Un accès direct à l'URL d'un numéro non acheté renvoie 403 |
| EF-FAN-04 | Le système doit permettre au membre de retrouver ses numéros achetés dans une bibliothèque afin de les relire | Ajout justifié : usage de la liseuse | S | V1 décrite | La bibliothèque liste tous les numéros acquis |

### 3.4 Abonnements (ABO)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-ABO-01 | Le système doit permettre au membre de s'abonner au fanzine, en papier ou en numérique, afin de recevoir les 4 numéros annuels | « Abonnement au fanzine (papier et numérique) » ; « 4 numéros/an, abonnement » | M | V1 décrite | Un abonnement payé est actif et visible dans l'espace membre |
| EF-ABO-02 | Le système doit permettre à l'abonné de renouveler son abonnement afin de ne pas perdre l'accès | « ou renouvellement » | M | V1 décrite | Un renouvellement prolonge la date de fin de 12 mois |
| EF-ABO-03 | Le système doit permettre à l'abonné de consulter et résilier son abonnement afin de garder la maîtrise de son engagement | Ajout justifié : droit du consommateur | S | V1 décrite | Une résiliation arrête le renouvellement à l'échéance |
| EF-ABO-04 | Le système doit permettre au visiteur de s'inscrire à la newsletter afin de suivre l'actualité | Site actuel : « abonnement fanzine + newsletter » ; ajout justifié : conserver l'existant | S | V1 décrite | Une inscription valide par e-mail confirme l'abonnement |

### 3.5 Recommandation (REC)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-REC-01 | Le système doit permettre au membre de recevoir des produits recommandés selon ses recherches et ses achats afin de découvrir des produits pertinents | « Système de recommandation de produits selon recherches et achats » | S | V1 décrite | Après un achat de Blu-ray d'horreur, des produits de la même catégorie sont proposés |
| EF-REC-02 | Le système doit permettre au membre de régler ses recommandations (activer, désactiver, thèmes) afin de contrôler ce qui lui est proposé | « régler notifications et recommandations » | S | V1 décrite | Une recommandation désactivée n'apparaît plus |
| EF-REC-03 | Le système doit permettre au membre de recevoir des recommandations de goodies du troc afin de relier achats et échanges | Ajout justifié : lie deux domaines du métier | C | V2 | Une annonce de troc proche de ses achats est proposée |

### 3.6 Espace de troc (TRO)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-TRO-01 | Le système doit permettre au membre de déposer une annonce d'échange ou de don (titre, catégorie, état, type) afin de proposer un goodie à la communauté | « proposer une liste de goodies à échanger ou donner » | M | V1 POC — US1 | Une annonce valide est enregistrée au statut « en attente de modération » |
| EF-TRO-02 | Le système doit permettre au membre de consulter les annonces publiées, filtrées par catégorie et type, paginées, afin de trouver un article (hypothèse H8) | « espace communautaire de troc entre particuliers » | M | V1 POC — US2 | Une consultation filtrée renvoie une page d'annonces publiées uniquement |
| EF-TRO-03 | Le système doit permettre au modérateur de valider ou refuser une annonce, avec motif obligatoire en cas de refus, afin de garantir la qualité de l'espace | « fonctionnalités de modération » | M | V1 POC — US2 | Un refus sans motif est rejeté ; une annonce validée devient publiée |
| EF-TRO-04 | Le système doit permettre au membre de gérer ses centres d'intérêt (catégories suivies) afin de cibler ses notifications | « notification [...] en relation avec ses centres d'intérêt » | M | V1 POC — US3 | Ajouter ou retirer une catégorie suivie est visible à la relecture du profil |
| EF-TRO-05 | Le système doit permettre au membre d'être notifié (in-app, notification stockée et consultable) d'une annonce publiée correspondant à ses centres d'intérêt afin de ne pas manquer un article (hypothèse H7) | « notification automatique quand un article en relation avec ses centres d'intérêt est proposé » | M | V1 POC — US3 | Une annonce publiée dans une catégorie suivie crée une notification en moins de 5 s |
| EF-TRO-06 | Le système doit permettre au membre de lister les articles qu'il recherche afin de signaler son besoin à la communauté | « lister les articles recherchés » | S | Hors POC (V1 décrite) | Un article recherché saisi apparaît dans la liste du membre |
| EF-TRO-07 | Le système doit permettre au membre d'être notifié selon son comportement de navigation afin de recevoir des alertes plus pertinentes | « idéalement aussi selon le comportement de navigation » | C | Hors POC (V2) | Une navigation répétée sur une catégorie déclenche une suggestion |
| EF-TRO-08 | Le système doit permettre au membre d'échanger par chat avec d'autres passionnés afin de convenir d'un troc | « chat entre passionnés » | S | Hors POC | Deux membres échangent un message visible des deux côtés |
| EF-TRO-09 | Le système doit permettre au membre de retirer sa propre annonce afin de la clore après un échange | Ajout justifié : une annonce servie doit disparaître | S | Hors POC | Une annonce retirée n'est plus listée |
| EF-TRO-10 | Le système doit permettre au membre de signaler une annonce afin d'alerter la modération | Ajout justifié : modération a posteriori | S | Hors POC | Un signalement crée une entrée dans la file du modérateur |

### 3.7 Espace membre et compte (MBR)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-MBR-01 | Le système doit permettre au visiteur de s'authentifier via Keycloak afin d'accéder à son espace | « utilisateur authentifié » ; [ADR-0006](../adr/0006-keycloak.md) | M | V1 POC | Un jeton OIDC valide donne accès aux API protégées ; sans jeton, 401 |
| EF-MBR-02 | Le système doit permettre au visiteur de créer un compte afin de devenir membre | Ajout justifié : pas d'inscription en libre-service en V1 (H5), nécessaire ensuite | M | V1 décrite | Un compte créé reçoit le rôle `membre` |
| EF-MBR-03 | Le système doit permettre au membre d'accéder à un espace dédié regroupant ses annonces, ses recherches, ses numéros, ses commandes et ses abonnements afin de tout suivre au même endroit | « Espace dédié de l'utilisateur authentifié » | M | V1 décrite | L'espace affiche chaque rubrique du membre connecté uniquement |
| EF-MBR-04 | Le système doit permettre au membre de régler ses notifications afin de choisir ce qu'il reçoit | « régler notifications et recommandations » | S | V1 décrite | Une notification désactivée n'est plus créée |
| EF-MBR-05 | Le système doit permettre au membre de consulter ses notifications afin de les relire | « notification automatique » ; H7 de T01 | M | V1 POC | Les notifications du membre sont listées, les plus récentes d'abord |
| EF-MBR-06 | Le système doit permettre au membre d'exporter et de supprimer ses données personnelles afin d'exercer ses droits RGPD | Ajout justifié : RGPD (ENF-06) | M | V1 décrite | Une demande de suppression efface ou anonymise les données du membre |

### 3.8 Chat (CHT)

Le chat lui-même est EF-TRO-08. Les exigences ci-dessous l'encadrent.

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-CHT-01 | Le système doit permettre au membre de signaler ou bloquer un interlocuteur afin de se protéger du harcèlement | Ajout justifié : chat entre particuliers | S | Hors POC | Un membre bloqué ne peut plus écrire au membre qui l'a bloqué |
| EF-CHT-02 | Le système doit permettre au modérateur de consulter un message signalé afin de trancher | Ajout justifié : modération du chat | S | Hors POC | Seuls les messages signalés sont lisibles par le modérateur |

### 3.9 Contenu éditorial (EDI)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-EDI-01 | Le système doit permettre au visiteur de lire les news sans authentification afin de suivre l'actualité du genre | « News et articles de fond accessibles à tout internaute » | M | V1 décrite | Une news s'ouvre sans compte |
| EF-EDI-02 | Le système doit permettre au visiteur de lire des articles de fond afin d'approfondir un sujet | « articles de fond » | M | V1 décrite | Un article de fond s'ouvre sans compte |
| EF-EDI-03 | Le système doit permettre à l'administrateur de publier, modifier et dépublier un contenu éditorial afin d'animer le site | Ajout justifié : site vitrine CMS existant à remplacer | M | V1 décrite | Un article publié apparaît côté visiteur, dépublié il disparaît |
| EF-EDI-04 | Le système doit permettre au visiteur de retrouver le contenu par catégorie ou mot-clé afin de naviguer facilement | Ajout justifié : volume d'archives sur 10 ans | C | V1 décrite | Une recherche renvoie les articles correspondants |

### 3.10 Administration et modération (ADM)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-ADM-01 | Le système doit permettre à l'administrateur de gérer les rôles des comptes (membre, modérateur, admin) afin de contrôler les droits | Ajout justifié : sécurité forte | M | V1 POC (script Keycloak, H5) | Un rôle retiré supprime l'accès correspondant |
| EF-ADM-02 | Le système doit permettre au modérateur de voir la file des annonces en attente afin de les traiter (voir EF-TRO-03) | « fonctionnalités de modération » | M | V1 POC | La file n'affiche que les annonces en attente |
| EF-ADM-03 | Le système doit permettre à l'administrateur de consulter un journal des actions sensibles afin de tracer qui a fait quoi | Ajout justifié : sécurité forte, plateforme commerciale | S | V1 décrite | Une validation ou un refus crée une ligne de journal datée avec l'auteur |
| EF-ADM-04 | Le système doit permettre à l'administrateur de gérer le catalogue (produits, prix, visibilité) afin de tenir l'offre à jour | Ajout justifié : vente en ligne | M | V1 décrite | Un produit modifié est mis à jour dans le catalogue |

### 3.11 Intégration SI magasins, stock, caisse (SI)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-SI-01 | Le système doit permettre au gestionnaire de stock de remplacer les échanges CSV manuels par des échanges automatisés afin de réduire les erreurs | « SI hétérogène, échanges CSV manuels » | S | V1 décrite | Un import de stock automatisé met à jour les quantités sans saisie manuelle |
| EF-SI-02 | Le système doit permettre au gestionnaire de stock de consulter le stock de chaque magasin (Angoulême, Aix-en-Provence, Lyon, Londres) afin de piloter la disponibilité | « stock propre à chaque magasin » | M | V1 décrite | Le stock est affiché par magasin |
| EF-SI-03 | Le système doit permettre au gestionnaire de stock d'enregistrer un transfert entre magasins afin de rééquilibrer les stocks | « avec transferts » | S | V1 décrite | Un transfert diminue la source et augmente la destination |
| EF-SI-04 | Le système doit recevoir les ventes de la caisse afin de garder un stock cohérent entre magasin et site | Ajout justifié : éviter la survente | M | V1 décrite | Une vente en caisse décrémente le stock visible en ligne |
| EF-SI-05 | Le système doit transmettre les commandes expédiées à La Poste afin de générer étiquette et suivi | « transporteur La Poste » | M | V1 décrite | Une commande expédiée possède un numéro de suivi |

### 3.12 Futures versions (ENC, EVE, FES)

| ID | Exigence | Source | Prio | Version | Vérification |
|---|---|---|---|---|---|
| EF-ENC-01 | Le système doit permettre au membre de mettre en vente un article aux enchères afin de le vendre au meilleur prix | « V2 : enchères type eBay » | S | V2 | Une enchère affiche le montant le plus élevé et sa date de fin |
| EF-ENC-02 | Le système doit permettre au membre d'enchérir sur un article afin d'en devenir l'acquéreur | « V2 : enchères type eBay » | S | V2 | Une offre inférieure à l'offre courante est refusée |
| EF-EVE-01 | Le système doit permettre au membre de visionner les productions Evil Ed (web séries, éditions restaurées) afin de les découvrir en ligne | « V2 : diffusion des productions Evil Ed » | S | V2 | Une production s'ouvre dans un lecteur pour un membre authentifié |
| EF-EVE-02 | Le système doit permettre au membre de soutenir un projet Evil Ed par crowdfunding afin de financer ses créations | « crowdfunding » (collectif Evil Ed) ; ajout justifié pour l'exposer en ligne | C | V2 | Une contribution de test s'ajoute à la jauge du projet |
| EF-FES-01 | Le système doit permettre au membre de visionner un film du festival en mode restreint afin d'y assister à distance | « V3 : diffusion en ligne des films du festival en mode restreint » | S | V3 | Un film n'est lisible que dans sa plage horaire |
| EF-FES-02 | Le système doit limiter le nombre de places par séance afin de respecter le mode restreint | « places limitées » | S | V3 | La séance complète refuse une réservation de plus |
| EF-FES-03 | Le système doit proposer des plages horaires fixes de diffusion afin d'organiser les séances | « plages horaires fixes » | S | V3 | Un film n'est pas accessible hors plage |
| EF-FES-04 | Le système doit permettre au visiteur de consulter le programme du festival (projections, ventes, masterclasses, tournois) afin de préparer sa venue | Contexte : « Festival annuel » ; ajout justifié | C | V3 | Le programme liste les 4 types d'événements |

## 4. Exigences non fonctionnelles

Les seuils reprennent ceux du [dossier qualité L1](../qualite/L1-dossier-qualite.md). Aucun n'est modifié ici.

| ID | Exigence | ISO 25010 | Indicateur | Seuil / critère | Source |
|---|---|---|---|---|---|
| ENF-01 | Authentifier tout accès non public par OIDC (Keycloak) et contrôler les rôles côté serveur | Sécurité → authenticité, confidentialité | I3 | 401 sans jeton, 403 sans le bon rôle | « Sécurité forte » ; ADR-0006 |
| ENF-02 | Ne livrer aucune vulnérabilité connue critique ou haute | Sécurité → résistance | I3 | 0 CRITICAL et 0 HIGH (Trivy), 0 alerte ZAP High | « Sécurité forte » ; L1 §2 I3 |
| ENF-03 | Ne stocker aucun secret dans le dépôt, les prompts ou les logs | Sécurité → confidentialité | I3 | 0 secret détecté (Gitleaks) | CLAUDE.md, « Interdits » |
| ENF-04 | Respecter le RGAA : bonnes pratiques sur l'écran POC, conformité complète ensuite | Capacité d'interaction → inclusivité | Hors indicateur (grille RGAA en recette T22, voir L1) | Grille RGAA remplie sans critère bloquant sur l'écran POC | « conforme RGAA » |
| ENF-05 | Héberger toutes les données dans l'Union européenne | Portabilité → adaptabilité ; Sécurité | — | Cible Kapsule ou OVHcloud (H4) ; démo k3d locale | « Hébergement en Europe » |
| ENF-06 | Respecter le RGPD : minimisation, droit d'accès et d'effacement, aucune donnée réelle en prototype | Sécurité → confidentialité | — | Jeux de données fictifs (H6) ; EF-MBR-06 en V1 décrite | Ajout justifié : données personnelles |
| ENF-07 | Tenir un p95 < 500 ms et moins de 1 % d'erreurs à 100 utilisateurs simultanés sur `GET /annonces` | Efficacité de performance → comportement temporel, capacité | I4 | JMeter, gate du jalon J4 | « Interface fluide » ; L1 I4 |
| ENF-08 | Offrir une interface fluide et ergonomique | Capacité d'interaction → facilité d'utilisation | I4 (partiel) | Pagination des listes ; p95 de ENF-07 | « Interface fluide, ergonomique » |
| ENF-09 | Garder le code testable : couverture de lignes ≥ 70 % | Maintenabilité → testabilité | I1 | JaCoCo bloquant dans `pom.xml`, Sonar ≥ 80 % sur le nouveau code | CLAUDE.md ; L1 I1 |
| ENF-10 | Garder la dette maîtrisée : note A et duplication ≤ 3 % sur le nouveau code | Maintenabilité → analysabilité, modifiabilité | I2 | Gate SonarQube (T15) | L1 I2 |
| ENF-11 | Rendre le service observable : métriques, logs, tableau de bord | Fiabilité ; Maintenabilité | I4 (suivi) | Histogrammes `http.server.requests` dans Grafana | L1 I4 ; ajout justifié |
| ENF-12 | Rester disponible aux pics (festival, sortie du fanzine) | Fiabilité → disponibilité | — (non chiffrée) | Valeur cible à fixer par le Lead Dev (point 3, §7) ; V1 sans haute disponibilité multi-zones | « plateforme commerciale » ; T01 hors périmètre |
| ENF-13 | Déployer sur Kubernetes par Helm, de façon reproductible | Portabilité → installabilité | — | Déploiement k3d par Helm en un jeu de commandes | ADR-0007 |
| ENF-14 | Ne jamais manipuler de numéro de carte : déléguer au prestataire de paiement | Sécurité → confidentialité | I3 (indirect) | Aucune donnée de carte en base ni en logs | Ajout justifié : plateforme commerciale |
| ENF-15 | Échanger avec les systèmes du SI via des formats documentés (API ou CSV normalisé) | Compatibilité → interopérabilité | — | Contrat d'échange décrit pour chaque flux EF-SI | « SI hétérogène » |
| ENF-16 | S'aligner sur les mesures de l'article 21 de NIS 2 (référentiel ReCyF), à titre volontaire tant que l'entreprise est hors champ | Sécurité | I3 (indirect) | Vérification : tableau de correspondance à jour dans [NIS2-applicabilite](../securite/NIS2-applicabilite.md) ; test MonEspaceNIS2 à la promulgation | Ajout justifié : NIS 2 / loi Résilience |

## 5. Matrice de traçabilité (troc)

Les tâches sont celles du backlog (T17 US1, T18 US2, T19 US3, T22 front). T20 = tests d'intégration, T21 = tests d'acceptation.

| Exigence | US | Tâche de réalisation | Tests |
|---|---|---|---|
| EF-TRO-01 | US1 | T17, T22 | T20, T21 |
| EF-TRO-02 | US2 | T18, T22 | T20, T21 |
| EF-TRO-03 | US2 | T18, T22 | T20, T21 |
| EF-TRO-04 | US3 | T19, T22 | T20, T21 |
| EF-TRO-05 | US3 | T19, T22 | T20, T21 |
| EF-TRO-06 à EF-TRO-10 | Aucune | Aucune (hors POC) | Aucun |
| EF-MBR-01 (authentification) | US1 à US3 | T11 (realm), T17 à T19 (resource server), T22 (connexion) | T20, T21 (cas 401) |
| EF-MBR-05 (consulter ses notifications) | US3 | T19, T22 | T20, T21 |
| EF-ADM-01 (rôles) | US2 | T11 (realm exporté, comptes de test par script, H5) | T21 (cas 403) |
| EF-ADM-02 (file d'attente de modération) | US2 | T18, T22 | T20, T21 |

Ce rattachement est celui du [backlog du troc](L5-backlog-troc.md) (routes `GET /api/v1/membres/moi/notifications` et `GET /api/v1/annonces/en-attente`).

## 6. Couverture du texte source

| Besoin du contexte | Exigences |
|---|---|
| Vente en ligne des produits de magasin ; figurines Evil Ed exclusives | EF-VEN-01 à 05, EF-CMD-01 à 05 |
| Numéros digitalisés et liseuse intégrée | EF-FAN-01 à 04 |
| Abonnement et renouvellement | EF-ABO-01 à 04 |
| Recommandation selon recherches et achats | EF-REC-01 à 03 |
| Troc, notification par centres d'intérêt, navigation, modération | EF-TRO-01 à 10, EF-ADM-02 |
| Espace dédié (annonces, recherches, réglages, chat, suivi, historique) | EF-MBR-01 à 06, EF-TRO-06, EF-TRO-08, EF-CMD-03 et 04 |
| News et articles de fond | EF-EDI-01 à 04 |
| Fluidité, RGAA, Europe, sécurité | ENF-01 à 08, ENF-16 (NIS 2) |
| V2 enchères et Evil Ed ; V3 festival | EF-ENC, EF-EVE, EF-FES |
| SI hétérogène, CSV, stocks, transferts, La Poste | EF-SI-01 à 05 |

## 7. Hypothèses et points à vérifier

Hypothèses prises :

1. Les hypothèses H5 à H9 de [T01](../cadrage/T01-cadrage-v1.md) sont reprises telles quelles ; le Lead Dev les a validées le 2026-12-16.
2. Le prestataire de paiement n'est pas choisi. Le choix passera par un ADR (CLAUDE.md : pas de technologie hors stack sans ADR).
3. Les exigences hors POC sont notées « V1 décrite » quand le contexte les attend pour la plateforme livrée, « V2 » ou « V3 » quand le texte les date.
4. EF-TRO-06 et EF-TRO-08 sont classées « Hors POC » sans version, comme imposé. Je les considère V1 décrite, sans l'affirmer.
5. EF-CHT-xx n'ajoute pas de chat : EF-TRO-08 porte la fonction, pour éviter un doublon.
6. Les priorités MoSCoW sont ma proposition, non issue du texte source.
7. Les exigences V2 et V3 sont décrites sans analyse détaillée ; elles seront reprises avant leur lancement.

Points à vérifier par le Lead Dev :

- [ ] Les ajouts marqués « ajout justifié » sont acceptés (panier, facture, newsletter, RGPD, journal d'audit, catalogue admin, signalement).
- [ ] La priorité Must des exigences de vente en ligne est cohérente avec une V1 limitée au troc.
- [ ] La disponibilité cible (ENF-12) est à chiffrer ; aucun chiffre n'existe dans L1.
- [ ] La mention « crowdfunding » (EF-EVE-02) est bien une exigence de la plateforme, pas seulement du collectif.
- [x] Les identifiants EF-TRO-01 à 05 sont identiques dans le [backlog du troc](L5-backlog-troc.md) et les tags Gherkin (vérifié par l'orchestrateur).
