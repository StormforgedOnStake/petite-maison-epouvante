# ADR-0006 : Keycloak comme fournisseur d'identité (OIDC)

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T11

## Contexte

Plateforme commerciale : sécurité forte exigée, trois rôles (membre, modérateur, admin), et
de futurs services (vente, abonnements) qui partageront la même identité. Hébergement UE.

## Décision

Keycloak 26 auto-hébergé, realm `pme`, flux Authorization Code + PKCE pour le front ;
`troc-service` est un resource server OAuth2 qui valide les JWT et mappe les rôles du realm.

## Conséquences

- Pas de stockage de mots de passe dans nos services ; MFA et politique de mots de passe centralisées.
- Keycloak devient un composant critique : sauvegarde du realm et haute dispo à décrire (hors POC).
- Bac à sable T11 pour valider l'intégration Spring Security.
