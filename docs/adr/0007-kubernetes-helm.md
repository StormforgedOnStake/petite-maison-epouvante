# ADR-0007 : Kubernetes et Helm pour le déploiement

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T10, T24

## Contexte

La consigne exige un déploiement orchestré, HTTPS, et une démonstration de montée en charge.
Hébergement en UE.

## Décision

Kubernetes : k3d en local, cluster managé européen en cible (Scaleway Kapsule ou OVHcloud,
choix en S3). Ingress NGINX + cert-manager pour TLS, packaging Helm, NetworkPolicies par zone.

## Conséquences

- Probes liveness / readiness déjà exposées par `troc-service` (Actuator).
- HPA possible pour la démonstration de charge (T24, T25).
- Bac à sable T10 avant tout manifeste de production.
