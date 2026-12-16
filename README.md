# La Petite Maison de l'Épouvante — Plateforme communautaire

[![CI](https://github.com/StormforgedOnStake/petite-maison-epouvante/actions/workflows/ci.yml/badge.svg)](https://github.com/StormforgedOnStake/petite-maison-epouvante/actions/workflows/ci.yml)

Monorepo de la V1 prototype de la plateforme de **La Petite Maison de l'Épouvante**
(enseigne horreur / fantastique). Le POC livre une seule fonctionnalité métier complète
et sécurisée : **l'espace de troc communautaire** (dépôt d'annonces d'échange ou de don,
modération, notification des membres intéressés), déployée sur Kubernetes avec une chaîne
DevSecOps outillée.

> Projet individuel évalué (bloc « Superviser et assurer le développement »).
> Rôle tenu : **Lead Developer**, avec une organisation par orchestrateur IA et sous-agents
> (voir [`CLAUDE.md`](CLAUDE.md) et [`.claude/agents/`](.claude/agents/)).

## Stack

| Domaine | Choix |
|---|---|
| Back-end | Java 21, Spring Boot 4.2 ([ADR-0002](docs/adr/0002-socle-java-spring-boot.md)) |
| Données | PostgreSQL 17 |
| Messagerie | RabbitMQ 4 |
| Identité | Keycloak (OIDC / OAuth2) |
| Orchestration | Kubernetes (k3d en local, cluster managé UE en cible), Helm |
| CI/CD | GitHub Actions |
| Qualité / sécurité (à venir) | JaCoCo, SonarQube, Trivy, Gitleaks, OWASP ZAP |
| Observabilité (à venir) | Micrometer, Prometheus, Grafana, Loki |

## Arborescence

```
.
├── services/
│   └── troc-service/        # Service Spring Boot « espace de troc » (POC)
├── infra/
│   ├── local/               # docker compose : PostgreSQL, RabbitMQ, Keycloak
│   ├── k8s/                 # Manifestes Kubernetes (S3-S6)
│   └── helm/                # Chart Helm (S4-S6)
├── docs/
│   ├── architecture/        # Modèle C4 (contexte, conteneurs)
│   ├── adr/                 # Architecture Decision Records
│   ├── conventions/         # Branches, commits, revue, Definition of Done
│   ├── qualite/             # Dossier qualité L1, journal des indicateurs
│   ├── securite/            # L2 Cycle de vie DevSecOps
│   ├── cicd/                # L3 Schéma CI/CD détaillé
│   ├── competences/         # L4 Compétences et formation
│   ├── exigences/           # L5 Exigences, backlog du troc (Gherkin dans services/troc-service)
│   ├── cadrage/             # Périmètre V1 et hypothèses
│   ├── backlog/             # Backlog versionné (CSV) et board Kanban
│   └── sprints/             # Comptes rendus de sprint
├── scripts/                 # Outillage (création du backlog sur GitHub)
├── .github/                 # CI, modèles de PR et d'issues, CODEOWNERS
├── .claude/agents/          # Sous-agents IA (archi, dev, devops, sécu, qualité, doc)
└── CLAUDE.md                # Conventions lues par l'orchestrateur IA
```

## Démarrage rapide

Prérequis : JDK 21, Docker (avec Compose v2). Maven est fourni par le wrapper `./mvnw`.

```bash
# 1. Dépendances locales (PostgreSQL, RabbitMQ, Keycloak)
cp infra/local/.env.example infra/local/.env
docker compose -f infra/local/compose.yaml --env-file infra/local/.env up -d

# 2. Build + tests + couverture du service de troc
cd services/troc-service
./mvnw verify

# 3. Lancer le service
./mvnw spring-boot:run
curl http://localhost:8080/api/v1/ping
curl http://localhost:8080/actuator/health
```

Image Docker du service :

```bash
docker build -t pme/troc-service:dev services/troc-service
docker run --rm -p 8080:8080 pme/troc-service:dev
```

## Documentation

- Architecture : [contexte C4](docs/architecture/c4-1-contexte.md), [conteneurs C4](docs/architecture/c4-2-conteneurs.md)
- Décisions : [index des ADR](docs/adr/README.md)
- Conventions : [CONTRIBUTING.md](CONTRIBUTING.md), [Definition of Done](docs/conventions/definition-of-done.md)
- Sprints : [sprint 0](docs/sprints/sprint-0.md), [sprint 1](docs/sprints/sprint-1.md), [sprint 2](docs/sprints/sprint-2.md)
- Qualité : [dossier qualité L1](docs/qualite/L1-dossier-qualite.md), [journal des indicateurs](docs/qualite/journal-indicateurs.md)
- Processus : [L2 cycle DevSecOps](docs/securite/L2-cycle-devsecops.md), [NIS 2 applicabilité](docs/securite/NIS2-applicabilite.md), [L3 pipeline CI/CD](docs/cicd/L3-pipeline-cicd.md), [L4 compétences et formation](docs/competences/L4-competences-formation.md)
- Exigences : [L5 exigences de la plateforme](docs/exigences/L5-exigences-fonctionnelles.md), [L5 backlog du troc](docs/exigences/L5-backlog-troc.md)
- Cadrage et backlog : [cadrage V1](docs/cadrage/T01-cadrage-v1.md), [backlog et board Kanban](docs/backlog/README.md)

## Pipeline CI

Chaque pull request vers `main` déclenche [`ci.yml`](.github/workflows/ci.yml) :
build Maven, tests unitaires, rapport de couverture JaCoCo (seuil bloquant), puis build de
l'image Docker. Les étapes SonarQube, Trivy, Gitleaks et ZAP sont ajoutées aux sprints S4-S5
(voir le [compte rendu du sprint 0](docs/sprints/sprint-0.md#suite)).
