# ADR-0012 : Publier par outbox transactionnelle et consommer de façon idempotente

- **Statut** : Proposé
- **Date** : 2026-12-16
- **Décideur** : Lead Dev (gate N3) ; rédigé par : agent-archi
- **Tâche** : T09 (implémentation T19, sprint 6)

## Contexte

À la validation d'une annonce (US2), il faut publier l'événement `AnnoncePubliee` sur RabbitMQ
pour notifier les abonnés en moins de 5 s (US3, EF-TRO-05). L'[ADR-0005](0005-rabbitmq.md)
signale le risque : la base (PostgreSQL) et le courtier (RabbitMQ) ne partagent pas de
transaction.

- Si on publie **avant** le commit et que le commit échoue : notification d'une annonce non publiée.
- Si on publie **après** le commit et que le pod s'arrête entre les deux : annonce publiée,
  aucune notification, et rien ne permet de rattraper (scénario US3-05 en échec, L5 §10 point 4).

Le backlog impose aussi : livraison au moins une fois, et **une seule notification par membre
et par annonce** même si l'événement arrive deux fois (US3-12).

Il faut aussi décider où tourne le consommateur : module interne ou service séparé.

## Décision

1. **Outbox transactionnelle** : la modération écrit, **dans la même transaction**, le nouveau
   statut de l'annonce, la ligne du journal d'audit de modération et une ligne dans la table
   `evenement_sortant` (identifiant = `evenementId`, contenu JSON conforme à
   [annonce-publiee.schema.json](../api/evenements/annonce-publiee.schema.json)).
2. **Relais planifié** toutes les **500 ms** dans `troc-service` : il lit les lignes non publiées
   (`SELECT ... FOR UPDATE SKIP LOCKED`, pour que plusieurs répliques ne publient pas la même
   ligne), publie sur l'exchange `annonces` avec **publisher confirms**, puis marque la ligne
   publiée seulement après l'accusé du courtier.
3. **Consommateur interne** à `troc-service` (paquet `fr.pme.troc.notification`) sur la file
   `troc.notifications`, **idempotent** : contrainte d'unicité `(membre, annonce)` sur la table
   des notifications ; un doublon est ignoré, puis le message est acquitté.
4. **Échecs** : file quorum avec `delivery-limit` à 3 ; au-delà, le message part vers
   `annonces.dlx` (fanout) puis `troc.notifications.dlq`. Une DLQ non vide déclenche une
   alerte (T23).

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. Outbox + relais planifié + consommateur idempotent (retenue)** | Aucun événement perdu entre la base et RabbitMQ ; aucune nouvelle technologie (PostgreSQL et Spring) ; facile à expliquer et à tester (Testcontainers, T20) | Une table et un relais à écrire ; latence ajoutée jusqu'à 500 ms (budget de 5 s respecté) ; doublons possibles, d'où l'idempotence |
| B. Publication après commit (`@TransactionalEventListener(AFTER_COMMIT)`) | Simple, pas de table | Perte de l'événement si le pod s'arrête entre commit et publication : contraire à US3 |
| C. Capture des changements (Debezium) | Aucun relais à écrire | Nouvelle brique lourde (Kafka Connect), hors stack, surdimensionnée |
| D. Registre de publication de Spring Modulith | Outbox fourni par un framework | Nouvelle dépendance (ADR requis) ; mécanisme moins visible, plus difficile à défendre pour un débutant |
| E. Consommateur dans un service séparé | Isolation, montée en charge indépendante | Un déployable, un compte RabbitMQ et des flux en plus, sans besoin V1 ; réversible plus tard car le contrat d'événement est figé |

## Conséquences

- **Positives** : garantie « au moins une fois » entre la base et le consommateur ; l'outbox est une
  trace technique de 30 jours, **pas** la trace d'audit (l'audit d'un an vient du journal de
  modération et des events Keycloak dans Loki, T18 et T23) ; la séquence est dessinée dans
  [zones-securite.md](../architecture/zones-securite.md#5-séquence-us3-de-bout-en-bout).
- **Négatives** : la table `evenement_sortant` grossit : purge des lignes publiées après une
  durée à fixer en T19 (proposition : 30 jours). Le relais interroge la base toutes les 500 ms
  par réplique (charge faible, à mesurer en T25).
- **Ordre** : l'ordre des messages n'est pas garanti entre répliques ; il n'est pas nécessaire
  (une notification par annonce, sans dépendance entre annonces).
- **À surveiller** : âge de la plus vieille ligne non publiée (métrique et alerte si > 5 s),
  profondeur de la DLQ (un message y reste 30 jours puis expire : traitement manuel obligatoire avant), temps entre modération et notification (indicateur US3 < 5 s).

## Sources

- Référence commune du sprint 3, décision d'architecture n° 2 et n° 3 ; section Messagerie.
- Pattern Transactional Outbox : https://microservices.io/patterns/data/transactional-outbox.html
- RabbitMQ, publisher confirms : https://www.rabbitmq.com/docs/confirms
- RabbitMQ, files quorum et `delivery-limit` : https://www.rabbitmq.com/docs/quorum-queues
- [L5 backlog](../exigences/L5-backlog-troc.md) §6 (US3) et §10 point 4.

> **Note (revue contradictoire N3, 2026-12-16)** : l'événement ne porte plus `titre` ni
> `auteurId` (minimisation RGPD exigée par L5 §6). Le consommateur, dans le même déployable,
> relit l'annonce en base par `annonceId` pour le titre et pour exclure l'auteur. `x-delivery-limit: 3`
> donne 4 livraisons au total (1 + 3 remises), mesuré en T12 ; les remises n'ont pas de délai :
> un back-off est à ajouter en T19.
