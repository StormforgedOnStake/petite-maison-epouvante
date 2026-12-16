#!/bin/sh
# Point d'entrée du conteneur RabbitMQ (bac à sable T12) : lance la création des utilisateurs en
# arrière-plan, puis remplace ce processus par le serveur RabbitMQ (PID 1, reçoit SIGTERM).
set -eu
rm -f /tmp/pme-utilisateurs-prets
/scripts/creer-utilisateurs.sh &
exec docker-entrypoint.sh rabbitmq-server
