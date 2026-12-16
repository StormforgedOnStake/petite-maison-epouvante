#!/bin/sh
# Crée (ou met à jour) les utilisateurs RabbitMQ à partir de variables d'environnement issues d'un
# Secret Kubernetes : aucun mot de passe, ni hash, n'est versionné (definitions.json n'en contient pas).
# Idempotent : relancé à chaque démarrage du pod, il aligne les mots de passe sur le Secret.
#   troc       : compte applicatif, sans étiquette, vhost « pme » seulement, droits minimaux :
#                aucune déclaration (la topologie vient de definitions.json), écriture sur l'exchange
#                « annonces », lecture de la file « troc.notifications ».
#   admin-pme  : compte d'exploitation pour la console (port-forward), étiquette administrator.
# Limite assumée : le mot de passe passe en argument de rabbitmqctl (visible par ps DANS ce conteneur).
set -eu

: "${PME_TROC_MOT_DE_PASSE:?variable absente (Secret rabbitmq-identifiants, clé troc-mot-de-passe)}"
: "${PME_ADMIN_MOT_DE_PASSE:?variable absente (Secret rabbitmq-identifiants, clé admin-mot-de-passe)}"

journal() {
  printf '{"time":"%s","level":"info","source":"creer-utilisateurs","msg":"%s"}\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$1"
}

journal "attente du démarrage du noeud RabbitMQ"
tentatives=0
until rabbitmqctl -q await_startup --timeout 20 >/dev/null 2>&1; do
  tentatives=$((tentatives + 1))
  if [ "$tentatives" -ge 15 ]; then
    journal "ECHEC : le noeud n'a pas démarré à temps"
    exit 1
  fi
done

# Crée l'utilisateur s'il n'existe pas, sinon réaligne son mot de passe.
assurer_utilisateur() {
  if rabbitmqctl -q list_users --silent 2>/dev/null | cut -f1 | grep -qx "$1"; then
    rabbitmqctl -q change_password "$1" "$2" >/dev/null
  else
    rabbitmqctl -q add_user "$1" "$2" >/dev/null
  fi
}

# Le vhost « pme » est créé par definitions.json ; on attend qu'il existe avant de poser les droits.
until rabbitmqctl -q list_vhosts --silent 2>/dev/null | grep -qx pme; do sleep 1; done

assurer_utilisateur troc "$PME_TROC_MOT_DE_PASSE"
rabbitmqctl -q set_user_tags troc >/dev/null
rabbitmqctl -q set_permissions -p pme troc '^$' '^annonces$' '^troc\.notifications$' >/dev/null

assurer_utilisateur admin-pme "$PME_ADMIN_MOT_DE_PASSE"
rabbitmqctl -q set_user_tags admin-pme administrator >/dev/null
rabbitmqctl -q set_permissions -p pme admin-pme '.*' '.*' '.*' >/dev/null

# Le compte par défaut « guest » (guest/guest) n'a rien à faire ici.
if rabbitmqctl -q list_users --silent 2>/dev/null | cut -f1 | grep -qx guest; then
  rabbitmqctl -q delete_user guest >/dev/null
  journal "utilisateur guest supprimé"
fi

touch /tmp/pme-utilisateurs-prets
journal "utilisateurs troc et admin-pme prêts"
