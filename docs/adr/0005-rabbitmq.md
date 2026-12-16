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
