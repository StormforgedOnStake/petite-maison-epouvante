# Sprint 2 — DevSecOps, CI/CD, compétences, exigences et user stories

Sprint planifié du 11 au 22 janvier 2027 (jalon J1 « Processus validé » le 22 janvier),
réalisé par anticipation le 16 décembre 2026.
Tâches : T04 à T08 (jalon GitHub [S2](https://github.com/StormforgedOnStake/petite-maison-epouvante/milestone/2)).

## Périmètre réalisé

| Tâche | Livrable | Fichiers |
|---|---|---|
| T04 Cycle de vie DevSecOps | L2 | [`docs/securite/L2-cycle-devsecops.md`](../securite/L2-cycle-devsecops.md) |
| T05 Schéma CI/CD détaillé | L3 | [`docs/cicd/L3-pipeline-cicd.md`](../cicd/L3-pipeline-cicd.md) |
| T06 Compétences et formation | L4 | [`docs/competences/L4-competences-formation.md`](../competences/L4-competences-formation.md) |
| T07 Exigences de la plateforme | L5 (partie 1) | [`docs/exigences/L5-exigences-fonctionnelles.md`](../exigences/L5-exigences-fonctionnelles.md) |
| T08 User stories et Gherkin | L5 (partie 2) | [`docs/exigences/L5-backlog-troc.md`](../exigences/L5-backlog-troc.md), [`features/*.feature`](../../services/troc-service/src/test/resources/features/) (40 scénarios) |

Avec L1 (sprint 1), les livrables L1 à L4 du jalon J1 sont en revue.

## Routage IA appliqué

Les cinq tâches sont N2 : sous-agent sur Sonnet, revue de l'orchestrateur (Opus), puis
lecture du diff par le Lead Dev. Les cinq briefs suivent le format de `CLAUDE.md` et ont été
lancés en parallèle avec une **référence commune** (jobs J1 à J9 pour L2 et L3, identifiants
EF-TRO-01 à 08 pour T07 et T08) afin que les livrables écrits en même temps restent cohérents.

| Tâche | Score (incert. / compos. / sécu / coût) | Niveau | Sous-agent (modèle) | Contrôle |
|---|---|---|---|---|
| T04 | 1/1/1/1 = 4 | N2 | agent-secu (Sonnet) | Revue orchestrateur + lecture du diff Lead Dev |
| T05 | 1/1/1/1 = 4 | N2 | agent-devops (Sonnet) | idem |
| T06 | 1/0/0/2 = 3 | N2 | agent-doc (Sonnet) | idem |
| T07 | 1/0/1/1 = 3 | N2 | agent-doc (Sonnet) | idem |
| T08 | 1/1/1/1 = 4 | N2 | agent-qualite (Sonnet) | idem + `./mvnw verify` vert |

T06 obtient 3 malgré un seul document : la compétence C5 est la moins couverte de la grille,
une erreur coûte cher en soutenance.

## Revue de l'orchestrateur

Vérifications outillées, pas seulement relues :

- **Gherkin** : les 3 fichiers passés au parseur officiel `@cucumber/gherkin`. Le fichier US3
  était **invalide** (7 lignes « Et, une fois… » : la virgule après le mot-clé n'est pas
  reconnue par Cucumber). Corrigé ; les 3 fichiers sont valides (10 + 16 + 14 scénarios).
  Sans ce contrôle, l'erreur serait apparue en S6 (T21).
- **Mermaid** : les 6 diagrammes passés au parseur `mermaid` : tous valides.
- **Cohérence** : seuils I1 à I4 identiques à L1 dans L2, L3 et L5 ; jobs J1 à J9 identiques
  entre L2 et L3 ; tags `@EF-TRO-0x` des `.feature` conformes à L5.

Corrections apportées aux retours des sous-agents :

| Livrable | Correction |
|---|---|
| L2 | Gherkin passé de « prévu » à « en place » ; CODEOWNERS décrit comme désignant le relecteur, pas comme une approbation bloquante (le ruleset n'en exige aucune) |
| L2, L3 | Écart CONTRIBUTING « 1 revue » noté comme corrigé par la PR de T01 |
| L4 | Dates des sprints reprises du planning (présentées à tort comme déduites) ; H4 validée |
| L5 exigences | Rattachement de EF-MBR-01, EF-MBR-05, EF-ADM-01, EF-ADM-02 aux tâches, au lieu d'un point ouvert |
| L5 exigences, L5 backlog | H5 à H9 indiquées comme validées le 2026-12-16 |

## Incohérences relevées dans l'existant (à traiter dans les tâches indiquées)

| Écart | Où le traiter |
|---|---|
| Nom de l'exchange RabbitMQ : `annonces` (ADR-0005) contre `annonces.publiees` (C4) | T09 (S3) |
| `HEALTHCHECK` du Dockerfile : `/dev/tcp` n'existe pas dans `dash` (`/bin/sh` d'Ubuntu), le conteneur serait toujours « unhealthy » | Issue dédiée, T14 (S4) |
| ADR-0008 place ZAP en S5 alors qu'il exige une application démarrée | T16 (S5) : ZAP sur l'image démarrée dans le job, puis sur k3d en S6 |
| `cancel-in-progress` annule aussi les exécutions sur `main` | T15 (S4) |
| `/actuator/prometheus` prévu par le C4 mais non exposé | T23 (S6) |
| Keycloak sans base dessinée, flux Loki absent du C4 | T09 (S3) |

## Mesures (journal)

- I1 couverture : 81,8 % (inchangé, aucun code Java modifié ; les `.feature` sont des ressources).
- I2 à I4 : non outillés, affichés « prévu Sx » dans le résumé de la CI.

## Décisions du Lead Dev (lecture du diff N2)

Validées le 2026-12-16 par le Lead Dev, selon les recommandations de l'orchestrateur :

1. **Contrat d'API du troc** (L5 backlog §2) : catégories, `etatObjet`, `VALIDER` / `REFUSER`,
   bornes, pagination, 404 plutôt que 403 sur une annonce non publiée d'un tiers. ✅ Proposition retenue ; T09 et T17 la figent.
2. **Un modérateur peut-il modérer sa propre annonce ?** ✅ Non (séparation des rôles) : scénario à ajouter en T18.
3. **US3 à 8 points** : ✅ découpée en US3a (centres d'intérêt) et US3b (notification), à refléter dans le backlog en S6.
4. **Formation** (L4 §6) : formation Kubernetes de 3 jours début février, 18 jours-personne ;
   niveaux actuels de l'équipe (hypothèses) à assumer en soutenance. ✅ Retenue.
5. **Embauches proposées** : un·e DevOps à temps plein, un·e QA à mi-temps, une prestation
   sécurité d'environ 8 jours. ✅ Retenues.
6. **Hors stack** (proposition, ADR requise, rien d'engagé) : SBOM, cosign, épinglage par SHA
   et digest, Alertmanager. ✅ Restent des propositions.

## Ajout : NIS 2 (demande du Lead Dev, 2026-12-16)

La directive NIS 2 et sa transposition française (loi « Résilience », adoptée définitivement
le 15 décembre 2026, pas encore promulguée) sont analysées dans
[`docs/securite/NIS2-applicabilite.md`](../securite/NIS2-applicabilite.md).
Conclusion : sous l'hypothèse d'une petite entreprise, la plateforme est **probablement hors
champ** aujourd'hui ; elle deviendrait entité importante (annexe II, place de marché en ligne)
au-delà de 50 salariés ou de 10 M€ de CA et de bilan. Le projet adopte quand même les 10 mesures
de l'article 21 comme référentiel volontaire : exigence ENF-16 (L5), §5 et §3.8 de L2, risque
R11 du doc de gestion de projet.

## Suite (S3)

T09 architecture C4 avec zones de sécurité (N3), bacs à sable T10 k3d + Ingress + cert-manager
(N3), T11 Keycloak + Spring Security (N3), T12 RabbitMQ sur Kubernetes ; jalon J2 le 5 février.
