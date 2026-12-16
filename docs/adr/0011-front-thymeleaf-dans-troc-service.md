# ADR-0011 : Servir le front en Thymeleaf depuis troc-service

- **Statut** : Proposé
- **Date** : 2026-12-16
- **Décideur** : Lead Dev (gate N3) ; rédigé par : agent-archi
- **Tâche** : T09 (impact T11, T22)

## Contexte

Le C4 du sprint 0 laissait ouvert le choix du front : React (SPA) ou Thymeleaf (rendu serveur).
L'hypothèse H11 du [cadrage](../cadrage/T01-cadrage-v1.md), validée par le Lead Dev, penche pour
Thymeleaf ; T09 doit la confirmer techniquement.

Contraintes :

- **RGAA** : bonnes pratiques sur un écran POC (ENF-04). Du HTML rendu côté serveur, avec
  formulaires natifs, est plus simple à rendre accessible qu'une SPA (gestion du focus, des
  annonces dynamiques, de l'historique).
- **Sécurité** : en SPA, le jeton d'accès vit dans le navigateur (exposé au XSS). En rendu
  serveur, le jeton reste côté serveur ; le navigateur n'a qu'un cookie de session.
- **Compétences et délai** : équipe Java ; une seule personne développe ; pas de chaîne
  JavaScript (npm, bundler) à sécuriser en plus (chaîne d'approvisionnement, NIS 2 art. 21 d).
- **Tests** : les tests front ↔ back sont exclus de la consigne ; le front n'est pas une expérimentation.

## Décision

Le front est en **Thymeleaf, servi par `troc-service`** (même déployable, paquet
`fr.pme.troc.web`). Pas de conteneur « front » séparé en V1.

- Le **web** est un client OIDC **confidentiel** `troc-web` : Authorization Code + PKCE (S256),
  session côté serveur, cookie `HttpOnly`, `Secure`, `SameSite=Lax`, protection CSRF de Spring
  Security active sur les formulaires.
- L'**API** `/api/**` reste un resource server JWT **sans état** (pas de session, pas de cookie,
  donc pas de CSRF), conforme au [contrat v1](../api/troc-api-v1.yaml).
- Le web appelle les services métier **en mémoire** (appel Java), pas l'API par HTTP.

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| **A. Thymeleaf dans troc-service (retenue)** | RGAA plus simple ; aucun jeton dans le navigateur ; un seul déployable ; compétences Java | Deux chaînes de filtres Spring Security à configurer (web et API) ; le front monte en charge avec le service |
| B. SPA React + API | Interface riche ; front et back découplés | Jeton dans le navigateur ou BFF à ajouter ; chaîne npm à sécuriser ; compétences à acquérir ; RGAA plus coûteux |
| C. Thymeleaf dans un service séparé | Front indépendant du service métier | Un déployable, un client OIDC et des flux réseau en plus, sans besoin V1 |

## Conséquences

- **Positives** : surface d'attaque réduite (pas de jeton côté navigateur) ; un seul
  conteneur à durcir, à scanner et à déployer ; écran RGAA (T22) en HTML natif.
- **Négatives** : `troc-service` porte deux styles d'authentification (session pour `/`, JWT
  pour `/api/**`) : deux `SecurityFilterChain` à tester séparément (T11). Le back-channel
  OIDC de `troc-service` vers Keycloak (échange du code) crée un flux Z2 → Z2 à autoriser
  par NetworkPolicy ([zones-securite.md](../architecture/zones-securite.md)).
- **Sessions** : en mémoire dans le pod en V1. Avec plusieurs répliques (HPA, T24), il faut
  l'affinité de session au niveau de Traefik, ou une session partagée (Spring Session JDBC,
  à acter par ADR). Point à trancher en T24.
- **À surveiller** : en-têtes CSP et échappement Thymeleaf (`th:text`, jamais `th:utext` sur
  du contenu de membre), vérifiés par ZAP (T16) et la grille RGAA (T22).

## Sources

- Hypothèse H11 : [T01-cadrage-v1.md](../cadrage/T01-cadrage-v1.md).
- Référence commune du sprint 3, décision d'architecture n° 1.
- Spring Security, client OAuth2 et resource server : https://docs.spring.io/spring-security/reference/servlet/oauth2/index.html
- OAuth 2.0 for Browser-Based Applications (IETF, recommandation du modèle BFF) : https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/
