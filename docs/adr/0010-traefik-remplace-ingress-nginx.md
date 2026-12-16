# ADR-0010 : Remplacer Ingress NGINX par Traefik

- **Statut** : Proposé
- **Date** : 2026-12-16
- **Décideur** : Lead Dev (gate N3) ; rédigé par : agent-archi
- **Tâche** : T09 (impact T10, T24)

## Contexte

L'[ADR-0007](0007-kubernetes-helm.md) a retenu Ingress NGINX pour la bordure (zone Z1) :
terminaison TLS, HSTS, routage vers `troc-service` et Keycloak.

Or le contrôleur communautaire Ingress NGINX (`kubernetes/ingress-nginx`) est **retiré depuis
mars 2026**. Kubernetes l'a annoncé le 11/11/2025 ; la CNCF l'a rappelé le 09/07/2026 : plus
aucun correctif de sécurité (CVE) n'est publié. La bordure est le composant le plus exposé
d'Internet. Y garder un logiciel sans correctifs contredit la contrainte « sécurité forte »
et la mesure d'art. 21 d) de NIS 2 (chaîne d'approvisionnement, voir
[NIS2-applicabilite §4](../securite/NIS2-applicabilite.md)).

Contraintes : petite équipe débutante sur Kubernetes (coût d'apprentissage), démo sur k3d
(H4), cible en UE, rien de nouveau à installer si possible.

## Décision

La bordure utilise **Traefik**, le contrôleur déjà intégré à k3s (donc à k3d), avec des
ressources standard `networking.k8s.io/v1 Ingress`, complétées par deux ressources Traefik :
un `Middleware` (en-têtes de sécurité dont HSTS) et une `TLSOption` (TLS 1.2 minimum).
Le port 80 redirige vers 443. La **Gateway API** est la trajectoire d'évolution documentée.

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. Traefik intégré à k3s (retenue)** | Déjà présent dans k3d : rien à installer ; maintenu ; ressources `Ingress` standard ; supporte aussi la Gateway API ; disponible en cible par chart Helm | Les réglages fins (en-têtes, TLS) passent par des CRD propres à Traefik, à apprendre |
| B. Garder Ingress NGINX | Connu, documentation abondante, aucun changement | Retiré : plus de correctifs de CVE. Faute de sécurité sur le composant le plus exposé |
| C. Contrôleur NGINX de F5 (`nginx/kubernetes-ingress`) | Produit maintenu, nom familier | Produit différent : annotations incompatibles ; installation en plus ; aucun gain par rapport à A |
| D. Gateway API dès la V1 (par exemple Envoy Gateway) | Standard d'avenir, rôles séparés (infra / appli) | Nouvelle brique à installer et à apprendre en S3, coût de formation ; aucun besoin V1 qui l'exige |

## Conséquences

- **Positives** : bordure maintenue et corrigée ; un composant de moins à installer en local ;
  le bac à sable T10 démarre plus vite.
- **Négatives** : la documentation existante cite Ingress NGINX (L2 §3.6 et §3.7, backlog
  T10, `infra/k8s/README.md`). L2 est en lecture seule pour T09 : l'écart est signalé ici et à
  corriger par le propriétaire de L2. La limitation de débit (L2 §3.7) passe par un
  `Middleware` Traefik `rateLimit` (T24).
- **Local / cible** : en local, Traefik tourne dans `kube-system` (installé par k3s) ; en
  cible, il est déployé par Helm dans le namespace `pme-bordure` (zone Z1).
- **À surveiller** : version de Traefik livrée par k3s `v1.37.3-k3s1` (veille des CVE, I3) ;
  le tableau de bord Traefik ne doit jamais être exposé ; `Ingress` est figé (« gelé ») mais
  reste GA et non retiré : passage à la Gateway API à rouvrir par un nouvel ADR si un besoin
  apparaît (routage avancé, plusieurs équipes).

## Sources

- Kubernetes, annonce du retrait d'Ingress NGINX (11/11/2025) : https://kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/
- CNCF, « Navigating the Ingress NGINX retirement » (09/07/2026) : https://cncf.io/blog/2026/07/09/navigating-the-ingress-nginx-retirement
- Référence commune du sprint 3 (versions épinglées : k3d v5.9.0, `rancher/k3s:v1.37.3-k3s1`).
