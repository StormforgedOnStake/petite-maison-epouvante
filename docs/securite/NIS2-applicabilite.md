# NIS 2 — Applicabilité à la plateforme et mesures retenues par le projet

- **Demande** : Lead Dev, 2026-12-16 (« il faut que tu parles des NIS 2 ») — complément de T04 (L2) et T07 (L5)
- **Niveau** : N2 (score 4/8 : incertitude 1, composants 1, sécurité 1, coût d'erreur 1)
- **Compétence évaluée** : C3 « Définir la politique de sécurité »
- **Liens** : [L2 Cycle DevSecOps](L2-cycle-devsecops.md), [L5 Exigences](../exigences/L5-exigences-fonctionnelles.md) (ENF-16), [L4 Compétences et formation](../competences/L4-competences-formation.md)
- **Statut** : proposé, revue N2 (orchestrateur, puis lecture du diff par le Lead Dev). Ce document n'est pas un avis juridique.

## 1. Ce qu'est NIS 2 et l'état de la transposition en France au 16/12/2026

La directive (UE) 2022/2555 « NIS 2 » impose un niveau commun de cybersécurité aux entités de
secteurs jugés importants. Trois articles structurent le projet :

- **Art. 20** : les dirigeants approuvent les mesures, en répondent et suivent une formation.
- **Art. 21** : dix mesures minimales de gestion des risques (voir §4).
- **Art. 23** : alerte précoce sous 24 h, notification sous 72 h, rapport final sous 1 mois (voir §5).

Sanctions maximales : 10 M€ ou 2 % du CA mondial pour une entité essentielle ; 7 M€ ou 1,4 %
pour une entité importante.

| Date | Événement |
|---|---|
| 17 octobre 2024 | Date limite de transposition de la directive |
| 12 mars 2025 | Projet de loi « Résilience des infrastructures critiques et renforcement de la cybersécurité » : première lecture au Sénat |
| 17 mars 2026 | ANSSI : Référentiel Cyber France (ReCyF), version de travail 2.5, 20 objectifs |
| 8 juillet 2026 | La Commission européenne saisit la CJUE contre la France pour défaut de transposition |
| 17 novembre 2026 | Première lecture à l'Assemblée |
| 10 décembre 2026 | Accord en commission mixte paritaire |
| 14 et 15 décembre 2026 | Adoption définitive : Assemblée (14), Sénat (15) |
| À venir | Promulgation, puis décrets d'application (liste des entités tenue par l'ANSSI, enregistrement, objectifs de sécurité, critères d'incident) ; délais de mise en conformité fixés par décret, **inconnus** |

Le texte transpose NIS 2, la directive REC et adapte le droit français au règlement DORA.
Environ 15 000 entités et 18 secteurs sont visés. Au 16 décembre 2026, la loi **n'est pas
encore promulguée** : aucune obligation française n'est donc encore opposable à l'entreprise.

## 2. L'entreprise est-elle concernée ?

Le critère se lit en deux temps : le **secteur** (annexes I et II), puis la **taille**.
Les micro et petites entreprises sont exclues, sauf exceptions (DNS, registres TLD,
communications électroniques, entités désignées).

```mermaid
flowchart TD
    A["Activité de la plateforme"] --> B{"Secteur des annexes I ou II ?"}
    B -- "Non (commerce de détail, édition, festival)" --> Z1["Hors champ NIS 2 pour ces activités"]
    B -- "Oui : place de marché en ligne (annexe II), à qualifier" --> C{"Au moins 50 salariés, ou CA et bilan supérieurs à 10 M€ ?"}
    C -- "Non (hypothèse actuelle)" --> D{"Exception : DNS, TLD, communications électroniques, entité désignée ?"}
    D -- "Non" --> Z2["Probablement hors champ aujourd'hui"]
    D -- "Oui" --> Z3["Dans le champ"]
    C -- "Oui" --> E["Entité importante (annexe II)"]
    Z2 --> F["Refaire le test MonEspaceNIS2 après promulgation et décrets"]
```

**Secteur.** Le commerce de détail (4 magasins), l'édition du fanzine et le festival ne sont
pas des secteurs NIS 2. En revanche, la plateforme, avec la vente en ligne et l'espace de troc
entre particuliers, peut relever de l'annexe II « places de marché en ligne ». La définition
renvoie au droit de la consommation : la qualification est **prudente, non tranchée** (voir §8).

**Taille.** L'effectif et le CA ne sont pas donnés par le sujet. Hypothèse raisonnable : petite
entreprise (moins de 50 salariés, CA inférieur ou égal à 10 M€). Seuil de bascule : franchir
50 salariés, ou 10 M€ de CA **et** de bilan, ferait de la plateforme une **entité importante**
(une entité essentielle supposerait l'annexe I et 250 salariés ou 50 M€ de CA, ce qui n'est pas
le cas d'une place de marché).

**Indirect.** L'hébergeur cloud français est lui-même dans le champ (annexe I, fournisseurs de
cloud et de centres de données). Des clients ou partenaires assujettis peuvent imposer des
clauses NIS 2 à l'entreprise au titre de la sécurité de la chaîne d'approvisionnement.

**Conclusion.** Sur les hypothèses retenues (petite entreprise), la plateforme est
**probablement hors champ NIS 2 aujourd'hui**, mais elle relèverait de l'annexe II dès
qu'elle franchirait un seuil, et elle subit déjà NIS 2 par ricochet (hébergeur, partenaires).
La conclusion tombe si l'effectif ou le CA réels dépassent les seuils : à confirmer.

## 3. Ce que le projet retient (décision)

Même hors champ, le projet **adopte l'article 21 de NIS 2 et le ReCyF comme référentiel
volontaire** (« conforme par conception »), pour quatre raisons :

1. la plateforme est commerciale et manipule des données de membres ;
2. la sécurité forte est une contrainte du projet ;
3. l'entreprise grossit : un seuil franchi ne doit pas imposer une reprise de zéro ;
4. la chaîne d'approvisionnement peut l'exiger contractuellement.

Conséquences : exigence [ENF-16](../exigences/L5-exigences-fonctionnelles.md) ; correspondance
du §4 tenue à jour ; aucun seuil de L2 n'est modifié. Cette décision ne crée ni
vulnérabilité ni nouvelle dépendance technique : aucune cotation CVSS n'est concernée.
Un ADR n'est pas requis (aucune technologie ajoutée) ; le Lead Dev peut en demander un.

## 4. Les 10 mesures de l'article 21 et leur correspondance

États : **en place** (un fichier du dépôt le prouve), **prévu Sx (Txx)**, **hors V1**.

| Mesure art. 21 | Mesure du projet | Fichier ou tâche | État |
|---|---|---|---|
| a. Analyse des risques et politiques de sécurité des SI | Politique DevSecOps, STRIDE par story, audit OWASP | [L2](L2-cycle-devsecops.md) ; STRIDE T17 à T19 ; audit T27, T28 | Politique en place ; STRIDE prévu S5 (T17, T18), S6 (T19) ; audit prévu S7 (T27, T28) |
| b. Gestion des incidents | Logs centralisés, alertes, audit de modération | L2 §3.8 ; T23 ; T18 | Prévu S6 (T23), S5 (T18) ; procédure de notification : hors V1 (§5) |
| c. Continuité, sauvegardes, gestion de crise | Sauvegardes PostgreSQL et export du realm décrits en cible | L2 §3.7 | Sauvegardes décrites, non déployées ; plan de continuité et gestion de crise : hors V1 |
| d. Sécurité de la chaîne d'approvisionnement | Dependabot, Trivy fs et image, hébergeur UE | [dependabot.yml](../../.github/dependabot.yml) ; T16 ; [ADR-0007](../adr/0007-kubernetes-helm.md) | Dependabot en place ; Trivy prévu S5 (T16) ; clauses contractuelles avec l'hébergeur : hors V1 |
| e. Acquisition, développement, maintenance, traitement des vulnérabilités | CI bloquante (tests, JaCoCo 70 %), Gitleaks, SAST, ZAP, politique de dérogation à 7 jours | [ci.yml](../../.github/workflows/ci.yml) ; L2 §4 ; T15, T16 | CI et politique de dérogation en place ; scans prévus S4 (T15), S5 (T16) ; divulgation coordonnée (aucun `SECURITY.md`) : hors V1 |
| f. Évaluation de l'efficacité des mesures | Relevé hebdomadaire des indicateurs, audit | [journal-indicateurs.md](../qualite/journal-indicateurs.md) ; T27 | Journal en place ; audit prévu S7 (T27) |
| g. Cyberhygiène et formation | Plan de compétences et formation de l'équipe | [L4](../competences/L4-competences-formation.md) (compétences S1 à S3, prestation sécurité, revues de PR) | Plan proposé en S2 ; pas de module de cyberhygiène pour toute l'entreprise ni de formation des dirigeants (art. 20) : hors V1 |
| h. Cryptographie et chiffrement | TLS et HSTS en bordure, sauvegardes chiffrées en UE | [ADR-0007](../adr/0007-kubernetes-helm.md) ; T10, T24 | Décidé ; prévu S3 (T10), S6 (T24) |
| i. Ressources humaines, contrôle d'accès, gestion des actifs | Rôles `membre`, `moderateur`, `admin`, moindre privilège, CODEOWNERS | [ADR-0006](../adr/0006-keycloak.md) ; T11 ; [CODEOWNERS](../../.github/CODEOWNERS) | CODEOWNERS en place ; rôles prévus S3 (T11) ; inventaire des actifs : hors V1 |
| j. MFA, communications sécurisées | MFA pour `moderateur` et `admin`, OIDC, TLS | L2 §3.7 ; T11 ; T24 | Prévu S3 (T11), S6 (T24) ; valeurs à valider |

Écarts restants, tous hors V1 : procédure de notification, plan de continuité, gestion de crise,
formation des dirigeants, inventaire des actifs, divulgation des vulnérabilités, clauses
d'hébergeur.

## 5. Notification d'incident (procédure cible, hors V1)

Procédure décrite, non outillée. Elle est déclenchée par le Lead Dev dès qu'un incident est qualifié
« significatif » (critères à fixer par décret, inconnus à ce jour).

| Échéance | Obligation | Contenu minimal | Destinataire |
|---|---|---|---|
| 24 h | Alerte précoce (NIS 2 art. 23) | Incident suspecté, nature, effet transfrontalier éventuel | Autorité désignée (ANSSI attendue, à confirmer par décret) |
| 72 h | Notification (NIS 2 art. 23) | Évaluation initiale, gravité, indicateurs de compromission | Idem |
| 1 mois | Rapport final (NIS 2 art. 23) | Description, cause, mesures prises | Idem |
| 72 h | Violation de données personnelles (RGPD art. 33), **déjà applicable** | Nature, données et personnes concernées, mesures | CNIL |

Étapes internes : (1) détecter via alertes T23 ; (2) qualifier et horodater la détection (le
délai court dès la connaissance) ; (3) contenir ; (4) notifier ; (5) tracer dans le journal ;
(6) tirer les leçons. Le RGPD s'applique indépendamment de NIS 2 : une même fuite peut déclencher
les deux notifications.

## 6. Veille

| Élément à surveiller | Action | Responsable |
|---|---|---|
| Promulgation de la loi Résilience | Relever la date, relire le texte final | Lead Dev |
| Décrets d'application | Relever seuils, critères d'incident, délais de mise en conformité | Lead Dev |
| ReCyF définitif (version de travail 2.5 au 17/03/2026) | Comparer ses 20 objectifs au tableau du §4 | Lead Dev |
| Test d'éligibilité MonEspaceNIS2 | Le faire dès promulgation et décrets, joindre la capture | Lead Dev, avec la direction |
| Croissance de l'effectif et du CA | Comparer aux seuils à chaque clôture | Direction |

## 7. Sources

- [InCyber — Le Parlement français adopte enfin la loi Résilience](https://incyber.org/article/nis-2-le-parlement-francais-adopte-enfin-la-loi-resilience/)
- [Pilote NIS2 — Loi Résilience NIS 2 France](https://www.pilote-nis2.fr/guides/loi-resilience-nis2-france)
- [Leto Legal — NIS 2, qui est concerné](https://www.leto.legal/guides/nis-2-qui-est-concerne)

Dates, seuils et plafonds proviennent de ces sources et de la directive (UE) 2022/2555, vérifiés par
l'orchestrateur le 2026-12-16. Sources secondaires : le texte promulgué fera foi.

## 8. Hypothèses et points à vérifier

Hypothèses :

1. Effectif inférieur à 50 et CA inférieur ou égal à 10 M€ : **hypothèse, non donnée par le sujet**.
2. La plateforme est qualifiée de place de marché en ligne par prudence.
3. L'hébergeur français est dans le champ ; ses obligations ne se transfèrent pas à l'entreprise.
4. Les décrets conserveront les seuils de la directive.

Points à vérifier par le Lead Dev :

- [ ] Effectif et CA réels (et bilan), pour confirmer ou infirmer la conclusion du §2.
- [ ] Qualification « place de marché en ligne » de l'espace de troc (droit de la consommation), avec un juriste.
- [ ] Promulgation, décrets, et critères d'incident significatif.
- [ ] Autorité destinataire des notifications et canal (ANSSI attendue).
- [ ] Clauses NIS 2 demandées par des clients ou par l'hébergeur.
- [ ] Je sais expliquer au jury pourquoi un référentiel volontaire se justifie hors champ.
