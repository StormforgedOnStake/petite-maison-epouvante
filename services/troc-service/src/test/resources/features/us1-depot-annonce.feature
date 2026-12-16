# language: fr
@US1 @EF-TRO-01
Fonctionnalité: US1 - Déposer une annonce d'échange ou de don
  En tant que membre connecté
  Je veux déposer une annonce d'échange ou de don
  Afin de proposer un objet à la communauté après modération

  # Hypothèses à valider en T09 / T17 : routes, catégories, types, états de l'objet,
  # bornes de longueur. Voir docs/exigences/L5-backlog-troc.md.

  Contexte:
    Étant donné les comptes de test suivants
      | pseudonyme | rôle       |
      | lucie_m    | membre     |
      | marc_b     | membre     |
      | nadia_mod  | moderateur |

  @nominal
  Scénario: US1-01 Un membre dépose une annonce d'échange
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce "Figurine Freddy Krueger" de catégorie "FIGURINES" et de type "ECHANGE"
    Alors la réponse a le statut 201
    Et la réponse contient l'identifiant de la nouvelle annonce
    Et l'annonce a le statut "EN_ATTENTE"
    Et l'auteur de l'annonce est "lucie_m"

  @nominal
  Plan du scénario: US1-02 Dépôt valide pour chaque type et catégorie
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce "<titre>" de catégorie "<categorie>" et de type "<type>"
    Alors la réponse a le statut 201
    Et l'annonce a le statut "EN_ATTENTE"

    Exemples:
      | titre                    | categorie | type     |
      | Figurine Michael Myers   | FIGURINES | ECHANGE  |
      | Lot de BD d'horreur      | BD        | DON      |
      | Affiche de film d'époque | AFFICHES  | ECHANGE  |
      | Jeu de plateau Mysterium | JEUX      | DON      |
      | Coffret DVD slashers     | FILMS     | ECHANGE  |
      | Bougies gothiques        | AUTRE     | DON      |

  @validation @limites
  Plan du scénario: US1-03 Les bornes de longueur valides sont acceptées
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce dont le champ "<champ>" fait <longueur> caractères
    Alors la réponse a le statut 201

    Exemples:
      | champ       | longueur |
      | titre       | 3        |
      | titre       | 100      |
      | description | 10       |
      | description | 2000     |

  @securite @authentification
  Plan du scénario: US1-04 Un dépôt sans jeton valide est refusé
    Étant donné un visiteur avec <situation>
    Quand le visiteur dépose une annonce "Figurine Pinhead" de catégorie "FIGURINES" et de type "DON"
    Alors la réponse a le statut 401
    Et la réponse est une erreur "application/problem+json"
    Et aucune annonce n'est créée

    Exemples:
      | situation                                 |
      | aucun jeton                               |
      | un jeton expiré                           |
      | un jeton signé par un émetteur inconnu    |

  @validation @erreur
  Plan du scénario: US1-05 Un champ obligatoire manquant est refusé avec le détail
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce sans le champ "<champ>"
    Alors la réponse a le statut 400
    Et la réponse est une erreur "application/problem+json"
    Et le détail de l'erreur désigne le champ "<champ>"
    Et aucune annonce n'est créée

    Exemples:
      | champ       |
      | titre       |
      | description |
      | categorie   |
      | type        |
      | etatObjet   |

  @validation @erreur
  Plan du scénario: US1-06 Une longueur hors bornes est refusée avec le détail
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce dont le champ "<champ>" fait <longueur> caractères
    Alors la réponse a le statut 400
    Et le détail de l'erreur désigne le champ "<champ>"
    Et aucune annonce n'est créée

    Exemples:
      | champ       | longueur |
      | titre       | 0        |
      | titre       | 2        |
      | titre       | 101      |
      | description | 9        |
      | description | 2001     |

  @validation @erreur
  Plan du scénario: US1-07 Une valeur hors liste est refusée avec le détail
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce dont le champ "<champ>" vaut "<valeur>"
    Alors la réponse a le statut 400
    Et le détail de l'erreur désigne le champ "<champ>"
    Et aucune annonce n'est créée

    Exemples:
      | champ     | valeur   |
      | categorie | VOITURES |
      | categorie | figurines|
      | type      | VENTE    |
      | etatObjet | CASSE    |

  @securite @integrite
  Scénario: US1-08 Le statut et l'auteur sont fixés par le serveur
    Étant donné le membre connecté "lucie_m"
    Quand "lucie_m" dépose une annonce en imposant le statut "PUBLIEE" et l'auteur "marc_b"
    Alors la réponse a le statut 201
    Et l'annonce a le statut "EN_ATTENTE"
    Et l'auteur de l'annonce est "lucie_m"

  @securite @propriete-des-donnees
  Scénario: US1-09 Une annonce en attente est visible de son auteur seulement
    Étant donné une annonce "Figurine Leatherface" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "lucie_m" consulte l'annonce "Figurine Leatherface"
    Alors la réponse a le statut 200
    Et l'annonce a le statut "EN_ATTENTE"

  @securite @propriete-des-donnees
  Scénario: US1-10 Une annonce en attente est invisible des autres membres
    Étant donné une annonce "Figurine Leatherface" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "marc_b" consulte l'annonce "Figurine Leatherface"
    Alors la réponse a le statut 404
    Et la liste des annonces publiées ne contient pas "Figurine Leatherface"
