# ADR-0005 : RabbitMQ pour les notifications asynchrones

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T12

## Contexte

US3 exige qu'une annonce publiée notifie les membres intéressés en moins de 5 s, sans
ralentir la modération. Le sujet prévoit aussi chat et notifications à terme.

## Décision

RabbitMQ 4 : exchange `annonces` (topic), clé de routage par catégorie, file de notifications
avec dead-letter queue. Intégration via Spring AMQP.

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **RabbitMQ** | Simple, routage par clé, DLQ, opérateur K8s | Pas de rejeu long terme |
| Kafka | Rejeu, très haut débit | Surdimensionné pour la V1, exploitation lourde |
| Appel synchrone | Aucune infra | Couplage, latence ajoutée à la modération |

## Conséquences

- Découplage producteur / consommateur ; bac à sable T12 pour valider le déploiement sur K8s.
- Risque de perte entre commit et publication : pattern outbox à trancher en T09.

> **Note (T09, 2026-12-16)** : noms définitifs : vhost `pme`, exchange `annonces` (topic,
> durable), clé de routage `annonce.publiee.<categorie en minuscules>` (ex.
> `annonce.publiee.figurines`), file quorum `troc.notifications`, dead-letter `annonces.dlx`
> vers `troc.notifications.dlq`. Le nom `annonces.publiees` du C4 du sprint 0 est abandonné.
> Publication fiable par outbox : voir [ADR-0012](0012-outbox-et-consommateur-idempotent.md) (proposé).

> **Note (T12, 2026-12-16)** : client = Spring AMQP classique (AMQP 0-9-1 : `RabbitTemplate` avec
> publisher confirms, `@RabbitListener`), starter `spring-boot-starter-rabbitmq`. Dans Spring Boot
> 4.2, `spring-boot-starter-amqp` désigne le client AMQP 1.0 : une première version du bac à
> sable l'utilisait ; abandonnée car elle demandait du code d'acquittement et de reconnexion
> maison. Aucune nouvelle technologie : même courtier, même protocole par défaut de RabbitMQ.
