# language: fr
@US3
Fonctionnalité: US3 - Être notifié des annonces correspondant à mes centres d'intérêt
  En tant que membre
  Je veux déclarer mes catégories d'intérêt et être notifié des nouvelles annonces publiées
  Afin de ne pas manquer un objet qui m'intéresse

  # H7 : la notification est stockée en base et lue via l'API, sans e-mail.
  # Délai de 5 secondes : mesuré entre la réponse de modération et la présence de la
  # notification dans l'API (interrogation répétée, échec au-delà de 5 s).
  # Hypothèses à valider en T09 / T19 : routes, format de la notification.

  Contexte:
    Étant donné les comptes de test suivants
      | pseudonyme | rôle       |
      | lucie_m    | membre     |
      | marc_b     | membre     |
      | zoe_k      | membre     |
      | nadia_mod  | moderateur |

  @EF-TRO-04 @nominal
  Scénario: US3-01 Un membre déclare ses centres d'intérêt
    Étant donné le membre connecté "marc_b"
    Quand "marc_b" déclare les centres d'intérêt "FIGURINES, BD"
    Alors la réponse a le statut 200
    Et les centres d'intérêt de "marc_b" sont "FIGURINES, BD"

  @EF-TRO-04
  Scénario: US3-02 Une nouvelle déclaration remplace la précédente
    Étant donné "marc_b" abonné aux catégories "FIGURINES, BD"
    Quand "marc_b" déclare les centres d'intérêt "JEUX"
    Alors les centres d'intérêt de "marc_b" sont "JEUX"

  @EF-TRO-04 @validation @erreur
  Plan du scénario: US3-03 Un centre d'intérêt invalide est refusé avec le détail
    Étant donné le membre connecté "marc_b"
    Quand "marc_b" déclare les centres d'intérêt "<valeur>"
    Alors la réponse a le statut 400
    Et la réponse est une erreur "application/problem+json"
    Et le détail de l'erreur désigne le champ "categories"

    Exemples:
      | valeur            |
      | VOITURES          |
      | FIGURINES, bd     |
      | FIGURINES, FIGURINES |

  @EF-TRO-04 @securite @authentification
  Scénario: US3-04 Déclarer des centres d'intérêt exige un jeton
    Étant donné un visiteur avec aucun jeton
    Quand le visiteur déclare les centres d'intérêt "FIGURINES"
    Alors la réponse a le statut 401

  @EF-TRO-05 @nominal @asynchrone
  Scénario: US3-05 Une annonce publiée notifie un membre abonné à sa catégorie
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et le modérateur connecté "nadia_mod"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Alors un événement "AnnoncePubliee" est publié sur RabbitMQ pour l'annonce "Figurine Chucky"
    Et "marc_b" reçoit une notification pour l'annonce "Figurine Chucky" dans un délai de 5 secondes
    Et la notification indique la catégorie "FIGURINES" et n'est pas lue

  @EF-TRO-05 @asynchrone
  Scénario: US3-06 Chaque membre abonné reçoit sa propre notification
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Et "zoe_k" abonnée aux catégories "FIGURINES, JEUX"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Alors "marc_b" reçoit une notification pour l'annonce "Figurine Chucky" dans un délai de 5 secondes
    Et "zoe_k" reçoit une notification pour l'annonce "Figurine Chucky" dans un délai de 5 secondes

  @EF-TRO-05 @asynchrone @refus
  Scénario: US3-07 Aucune notification pour une annonce refusée
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "nadia_mod" refuse l'annonce "Figurine Chucky" avec le motif "Photo non conforme"
    Alors aucun événement "AnnoncePubliee" n'est publié pour l'annonce "Figurine Chucky"
    Et une fois les événements traités, "marc_b" n'a aucune notification

  @EF-TRO-05 @asynchrone @attente
  Scénario: US3-08 Aucune notification tant que l'annonce est en attente
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Quand "lucie_m" dépose une annonce "Figurine Chucky" de catégorie "FIGURINES" et de type "DON"
    Alors aucun événement "AnnoncePubliee" n'est publié pour l'annonce "Figurine Chucky"
    Et une fois les événements traités, "marc_b" n'a aucune notification

  @EF-TRO-05 @asynchrone @ciblage
  Scénario: US3-09 Pas de notification pour un membre non abonné
    Étant donné "marc_b" sans aucun centre d'intérêt
    Et "zoe_k" abonnée aux catégories "BD"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Alors un événement "AnnoncePubliee" est publié sur RabbitMQ pour l'annonce "Figurine Chucky"
    Et une fois les événements traités, "marc_b" n'a aucune notification
    Et une fois les événements traités, "zoe_k" n'a aucune notification

  @EF-TRO-05 @asynchrone @ciblage
  Scénario: US3-10 L'auteur de l'annonce n'est pas notifié de sa propre publication
    Étant donné "lucie_m" abonnée aux catégories "FIGURINES"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Alors une fois les événements traités, "lucie_m" n'a aucune notification

  @EF-TRO-04 @EF-TRO-05 @asynchrone
  Scénario: US3-11 Se désabonner arrête les notifications
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Et "marc_b" déclare les centres d'intérêt "BD"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Alors une fois les événements traités, "marc_b" n'a aucune notification

  @EF-TRO-05 @asynchrone @resilience @integration
  Scénario: US3-12 Un événement livré deux fois ne crée qu'une notification
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Quand "nadia_mod" valide l'annonce "Figurine Chucky"
    Et l'événement "AnnoncePubliee" de l'annonce "Figurine Chucky" est livré une seconde fois
    Alors une fois les événements traités, "marc_b" a exactement 1 notification

  @EF-TRO-05 @securite @propriete-des-donnees
  Scénario: US3-13 Un membre ne lit que ses propres notifications
    Étant donné "marc_b" abonné aux catégories "FIGURINES"
    Et une annonce "Figurine Chucky" de catégorie "FIGURINES" en attente déposée par "lucie_m"
    Et "nadia_mod" valide l'annonce "Figurine Chucky"
    Et "marc_b" reçoit une notification pour l'annonce "Figurine Chucky" dans un délai de 5 secondes
    Quand "zoe_k" consulte ses notifications
    Alors la réponse a le statut 200
    Et la liste des notifications est vide

  @EF-TRO-05 @securite @authentification
  Scénario: US3-14 Consulter les notifications exige un jeton
    Étant donné un visiteur avec aucun jeton
    Quand le visiteur consulte ses notifications
    Alors la réponse a le statut 401
