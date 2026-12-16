# ADR-0002 : Socle back-end Java 21 et Spring Boot 4.2

- **Statut** : Proposé (version à confirmer par le Lead Dev)
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T14 (anticipé au sprint 0)

## Contexte

La stack Spring Boot a été validée le 16/12/2026. Le plan de gestion de projet mentionnait
« Spring Boot 3 » ; or en décembre 2026 la ligne 3.x n'a plus de support open source et la
version 4.2.0 vient de sortir (4.1.x en maintenance). La V1 doit tourner jusqu'à la
soutenance d'avril 2027 et l'audit sécurité (L10) pénaliserait un socle hors support.

## Décision

Java 21 (LTS) et Spring Boot **4.2.0**, build Maven via wrapper (`./mvnw`, Maven 3.9.11).

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| Spring Boot 3.5 | Documentation abondante | Support OSS terminé : CVE non corrigées, mauvais signal à l'audit |
| Spring Boot 4.1 | Version mûre | Fin de support OSS plus proche |
| **Spring Boot 4.2** | Support le plus long, Java 21+, threads virtuels | Version récente, certains exemples en ligne encore en 3.x |

## Conséquences

- Starters renommés en 4.x (`spring-boot-starter-webmvc`, starters de test par module).
- Dependabot suit les versions de patch ; montée de version mineure = nouvel ADR.
