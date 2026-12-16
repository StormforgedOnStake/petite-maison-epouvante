# CLAUDE.md — Orchestrateur IA

Ce fichier est lu par la session principale (orchestrateur, Claude Opus) et par chaque
sous-agent. Il porte les conventions du projet ; le Lead Developer (humain) en est le
propriétaire.

## Contexte

- Projet : V1 prototype de la plateforme de La Petite Maison de l'Épouvante.
- POC : **espace de troc** (US1 dépôt d'annonce, US2 modération, US3 notification RabbitMQ).
- Stack : Java 21, Spring Boot 4.2, PostgreSQL, RabbitMQ, Keycloak (OIDC), Kubernetes + Helm,
  GitHub Actions. Voir `docs/adr/`.
- Contraintes : hébergement UE, sécurité forte, bonnes pratiques RGAA sur l'écran POC.

## Rôles

- **Lead Dev (humain)** : fixe le besoin, arbitre le périmètre, passe les gates, porte la soutenance.
  Il ne délègue jamais la compréhension : tout livrable doit pouvoir être expliqué par lui.
- **Orchestrateur** : découpe en tâches, note la complexité, rédige le brief, choisit le
  sous-agent, relit le retour, vérifie la cohérence entre livrables, tient le backlog à jour.
- **Sous-agents** (`.claude/agents/`) : une tâche à la fois, contexte minimal, rendent
  livrable + hypothèses + points à vérifier.

## Niveaux de complexité

Chaque critère vaut 0, 1 ou 2 : incertitude technique, composants touchés, impact sécurité /
données, coût d'une erreur. Score total 0–8.

| Niveau | Score | Modèle | Contrôle avant intégration |
|---|---|---|---|
| N1 Simple | 0–2 | Haiku | CI verte + relecture rapide de l'orchestrateur |
| N2 Intermédiaire | 3–5 | Sonnet | CI verte + revue orchestrateur + lecture du diff par le Lead Dev |
| N3 Complexe | 6–8 | Opus | Second avis d'un agent N3 contradicteur + gate Lead Dev |

Escalade : un livrable rejeté deux fois monte d'un niveau ; un échec en N3 revient au Lead Dev.
Un sous-agent couvrant plusieurs niveaux est appelé avec le modèle du niveau de la tâche
(paramètre `model` de l'appel), son fichier fixant le modèle par défaut.

## Brief standard (orchestrateur → sous-agent)

```
Objectif : <une phrase>
Tâche : Txx / USx — niveau Nx (score x/8)
Contexte : <strict nécessaire>
Entrées : <fichiers>
Livrable attendu : <fichier(s), format>
Critères d'acceptation : <liste vérifiable>
Contraintes : <versions, conventions>
Interdit : <ce que l'agent ne doit pas toucher>
```

Retour attendu : livrable, hypothèses prises, points à vérifier.

## Conventions du dépôt

- Branches, commits, PR : `CONTRIBUTING.md`. Une PR = une tâche `Txx` ou une story `USx`.
- Toute décision structurante → un ADR dans `docs/adr/` (modèle `0000-modele.md`).
- Code Java : paquets par fonctionnalité sous `fr.pme.troc`, tests dans la même PR.
- Build : `cd services/troc-service && ./mvnw verify` doit passer avant toute PR.
- Couverture JaCoCo ≥ 70 % sur le service (bloquant dans `pom.xml`).

## Interdits

- Aucun secret réel dans le dépôt, les prompts ou les logs (utiliser `.env`, ignoré par Git).
- Pas de push sur `main`, pas de désactivation de test ou de seuil pour faire passer la CI.
- Pas de nouvelle dépendance ou technologie hors stack sans ADR validé par le Lead Dev.
