# Manifestes Kubernetes

| Dossier | Contenu | Tâche |
|---|---|---|
| [`bacs-a-sable/`](bacs-a-sable/README.md) | Bac à sable 1 : k3d + Traefik (intégré à k3s) + cert-manager, TLS de bout en bout, zones (namespaces), Pod Security Admission, NetworkPolicies. Démarrage en une commande : `bacs-a-sable/scripts/demarrer.sh` | S3 (T10) |
| `bacs-a-sable/keycloak/` | Keycloak 26.8.3, realm `pme` (voir `infra/keycloak/`) | S3 (T11) |
| `bacs-a-sable/rabbitmq/` | RabbitMQ 4.4.2, publication / consommation `AnnoncePubliee` | S3 (T12) |
| à venir | NetworkPolicies complètes, HPA, Secrets, chart Helm (voir `docs/architecture/c4-2-conteneurs.md` pour les zones) | S6 (T24) |

Bordure : **Traefik** remplace Ingress NGINX (contrôleur retiré depuis mars 2026, voir ADR-0010).

Zones = namespaces (label `pme.fr/zone`) : `kube-system` (Z1 bordure, Traefik en local),
`pme-app` (Z2), `pme-donnees` (Z3), `pme-outillage` (Z4), plus `cert-manager`.

Cluster local : k3d (`kubectl` et les scripts visent uniquement le contexte `k3d-pme-t10`).
Cluster cible : Kubernetes managé hébergé en UE (ADR à venir).
