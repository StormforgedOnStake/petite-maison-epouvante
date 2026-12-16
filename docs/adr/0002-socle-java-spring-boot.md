# ADR-0002 : Socle back-end Java 21 et Spring Boot 4.2

- **Statut** : Accepté (validé par le Lead Dev le 2026-12-16)
- **Date** : 2026-12-16
- **Décideur** : Lead Dev
- **Tâche** : T14 (anticipé au sprint 0)

## Contexte

La stack Spring Boot a été validée le 16/12/2026. Le plan de gestion de projet mentionnait
« Spring Boot 3 » ; or en décembre 2026 la ligne 3.x n'a plus de support open source et la
version 4.2.0 vient de sortir. La V1 doit tourner jusqu'à la soutenance d'avril 2027 et
l'audit sécurité (L10) pénaliserait un socle hors support.

Calendrier de support officiel (API `generations` de spring.io, relevé le 2026-12-16) :

| Ligne | Sortie | Fin du support OSS | Fin du support commercial |
|---|---|---|---|
| 4.0.x | 2025-11-30 | 2026-12-31 | 2027-12-31 |
| 4.1.x | 2026-06-30 | 2027-07-31 | 2028-07-31 |
| **4.2.x** | 2026-11-30 | **2027-12-31** | 2028-12-31 |

Source : https://api.spring.io/projects/spring-boot/generations

## Décision

Java 21 (LTS) et Spring Boot **4.2.0**, build Maven via wrapper (`./mvnw`, Maven 3.9.11).

## Options envisagées

| Option | Pour | Contre |
|---|---|---|
| Spring Boot 3.5 | Documentation abondante | Support OSS terminé : CVE non corrigées, mauvais signal à l'audit |
| Spring Boot 4.1 | Version mûre | Fin du support OSS le 2027-07-31, 3 mois seulement après la soutenance |
| **Spring Boot 4.2** | Support OSS jusqu'au 2027-12-31, couvre toute la durée du projet | Version récente, certains exemples en ligne encore en 3.x |

## Conséquences

- Le socle reste supporté pendant tout le projet (S1 à la soutenance d'avril 2027) avec 8 mois de marge.
- Starters renommés en 4.x (`spring-boot-starter-webmvc`, starters de test par module).
- Dependabot suit les versions de patch ; montée de version mineure = nouvel ADR.
