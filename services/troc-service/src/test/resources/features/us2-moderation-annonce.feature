# language: fr
@US2 @EF-TRO-03
Fonctionnalité: US2 - Modérer une annonce
  En tant que modérateur
  Je veux valider ou refuser une annonce en attente
  Afin que seules les annonces conformes soient publiées

  # Les scénarios de consultation filtrée portent aussi @EF-TRO-02.
  # Hypothèses à valider en T09 / T18 : routes, décisions VALIDER / REFUSER, bornes du motif.

  Contexte:
    Étant donné les comptes de test suivants
      | pseudonyme | rôle       |
      | lucie_m    | membre     |
      | marc_b     | membre     |
      | nadia_mod  | moderateur |
      | yann_mod   | moderateur |

  @nominal
  Scénario: US2-01 Valider une annonce la publie et la rend visible
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Alors la réponse a le statut 200
    Et l'annonce "Figurine Chucky" a le statut "PUBLIEE"
    Et la liste des annonces publiées contient "Figurine Chucky"

  @nominal
  Scénario: US2-02 Refuser une annonce avec un motif la retire de la file
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" refuse l'annonce "Figurine Chucky" avec le motif "Photo non conforme"
    Alors la réponse a le statut 200
    Et l'annonce "Figurine Chucky" a le statut "REFUSEE"
    Et la liste des annonces publiées ne contient pas "Figurine Chucky"
    Et "lucie_m" voit le motif "Photo non conforme" sur l'annonce "Figurine Chucky"

  @validation @erreur
  Plan du scénario: US2-03 Un refus sans motif exploitable est rejeté avec le détail
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" refuse l'annonce "Figurine Chucky" <motif>
    Alors la réponse a le statut 400
    Et la réponse est une erreur "application/problem+json"
    Et le détail de l'erreur désigne le champ "motif"
    Et l'annonce "Figurine Chucky" a le statut "EN_ATTENTE"

    Exemples:
      | motif                  |
      | sans motif             |
      | avec un motif vide     |
      | avec un motif blanc    |
      | avec un motif de 501 caractères |

  @validation @erreur
  Scénario: US2-04 Une décision inconnue est rejetée
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" modère l'annonce "Figurine Chucky" avec la décision "ARCHIVER"
    Alors la réponse a le statut 400
    Et le détail de l'erreur désigne le champ "decision"
    Et l'annonce "Figurine Chucky" a le statut "EN_ATTENTE"

  @securite @autorisation
  Plan du scénario: US2-05 Un membre sans rôle modérateur ne peut pas modérer
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le membre connecté "marc_b"
    Quand "marc_b" <action> l'annonce "Figurine Chucky"
    Alors la réponse a le statut 403
    Et la réponse est une erreur "application/problem+json"
    Et l'annonce "Figurine Chucky" a le statut "EN_ATTENTE"

    Exemples:
      | action |
      | valide |
      | refuse |

  @securite @autorisation
  Scénario: US2-06 L'auteur ne peut pas modérer sa propre annonce sans le rôle
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "lucie_m" valide l'annonce "Figurine Chucky"
    Alors la réponse a le statut 403
    Et l'annonce "Figurine Chucky" a le statut "EN_ATTENTE"

  @securite @authentification
  Scénario: US2-07 Une modération sans jeton est refusée
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et un visiteur avec aucun jeton
    Quand le visiteur valide l'annonce "Figurine Chucky"
    Alors la réponse a le statut 401
    Et l'annonce "Figurine Chucky" a le statut "EN_ATTENTE"

  @erreur
  Plan du scénario: US2-08 Modérer une annonce inconnue renvoie 404
    Étant donné le modérateur connecté "nadia_mod"
    Quand "nadia_mod" <action> une annonce inconnue
    Alors la réponse a le statut 404
    Et la réponse est une erreur "application/problem+json"

    Exemples:
      | action |
      | valide |
      | refuse |

  @erreur @etat
  Plan du scénario: US2-09 Une annonce déjà modérée ne peut plus l'être
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" déjà <etat>
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" <action> l'annonce "Figurine Chucky"
    Alors la réponse a le statut 409
    Et la réponse est une erreur "application/problem+json"
    Et l'annonce "Figurine Chucky" a le statut "<statut>"

    Exemples:
      | etat     | action | statut   |
      | validée  | valide | PUBLIEE  |
      | validée  | refuse | PUBLIEE  |
      | refusée  | valide | REFUSEE  |
      | refusée  | refuse | REFUSEE  |

  @concurrence @integration
  Scénario: US2-10 Deux modérations simultanées ne produisent qu'une décision
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et deux modérateurs connectés "nadia_mod" et "yann_mod"
    Quand les deux modérateurs valident simultanément l'annonce "Figurine Chucky"
    Alors exactement une réponse a le statut 200
    Et l'autre réponse a le statut 409
    Et l'annonce "Figurine Chucky" a le statut "PUBLIEE"

  @modération @file-attente
  Scénario: US2-11 Le modérateur consulte les annonces en attente
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et une annonce "Lot de BD" de catégorie "BD" en attente déposée par "marc_b"
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" consulte les annonces en attente
    Alors la réponse a le statut 200
    Et la liste contient "Figurine Chucky" puis "Lot de BD"

  @securite @autorisation @propriete-des-donnees
  Scénario: US2-12 Un membre ne consulte pas la file de modération
    Étant donné une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le membre connecté "marc_b"
    Quand "marc_b" consulte les annonces en attente
    Alors la réponse a le statut 403

  @EF-TRO-02 @recherche
  Plan du scénario: US2-13 La liste publiée se filtre par catégorie et par type
    Étant donné les annonces publiées suivantes
      | titre                 | categorie | type    |
      | Figurine Chucky       | FIGURINES | ECHANGE |
      | Figurine Jason        | FIGURINES | DON     |
      | Lot de BD d'horreur   | BD        | DON     |
    Et le membre connecté "marc_b"
    Quand "marc_b" consulte les annonces publiées de catégorie "<categorie>" et de type "<type>"
    Alors la réponse a le statut 200
    Et la liste contient exactement <nombre> annonce(s)

    Exemples:
      | categorie | type    | nombre |
      | FIGURINES |         | 2      |
      | FIGURINES | DON     | 1      |
      |           | DON     | 2      |
      | BD        | ECHANGE | 0      |
      |           |         | 3      |

  @EF-TRO-02 @recherche @pagination
  Scénario: US2-14 La liste publiée est paginée
    Étant donné 25 annonces publiées
    Et le membre connecté "marc_b"
    Quand "marc_b" consulte les annonces publiées en page 0 avec une taille de 10
    Alors la réponse a le statut 200
    Et la liste contient exactement 10 annonce(s)
    Et le nombre total d'annonces est 25

  @EF-TRO-02 @securite @authentification
  Scénario: US2-15 La liste publiée exige un jeton
    Étant donné un visiteur avec aucun jeton
    Quand le visiteur consulte les annonces publiées
    Alors la réponse a le statut 401

  @EF-TRO-02 @validation @erreur
  Plan du scénario: US2-16 Un paramètre de recherche invalide est refusé
    Étant donné le membre connecté "marc_b"
    Quand "marc_b" consulte les annonces publiées avec le paramètre "<parametre>" égal à "<valeur>"
    Alors la réponse a le statut 400
    Et le détail de l'erreur désigne le champ "<parametre>"

    Exemples:
      | parametre | valeur   |
      | categorie | VOITURES |
      | type      | VENTE    |
      | page      | -1       |
      | taille    | 51       |
