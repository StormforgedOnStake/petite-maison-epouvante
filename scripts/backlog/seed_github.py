#!/usr/bin/env python3
"""Crée sur GitHub les labels, jalons (sprints) et issues du backlog (T02).

Source de vérité : docs/backlog/backlog.csv. Le script est idempotent : il ne crée que ce
qui manque (label par nom, jalon par titre, issue par préfixe « Txx - » / « USx - ») et ne
modifie ni ne ferme rien. Il n'utilise que l'API REST via `gh api`.

Usage :
    python3 scripts/backlog/seed_github.py --repo OWNER/REPO [--dry-run]
"""

from __future__ import annotations

import argparse
import csv
import json
import subprocess
import sys
from pathlib import Path

CSV_PATH = Path(__file__).resolve().parents[2] / "docs" / "backlog" / "backlog.csv"

# Dernier jour de chaque sprint (doc de gestion de projet, section Planning).
SPRINTS = {
    "S1": ("2027-01-08", "Cadrage, dépôt, indicateurs qualité (4 au 8 janv.)"),
    "S2": ("2027-01-22", "DevSecOps, CI/CD, compétences, exigences et user stories ; jalon J1"),
    "S3": ("2027-02-05", "Architecture et bacs à sable ; jalon J2"),
    "S4": ("2027-02-19", "Rapport d'expérimentation, squelette, premier pipeline"),
    "S5": ("2027-03-05", "US1, US2, scans de sécurité, tests d'intégration"),
    "S6": ("2027-03-19", "US3, tests d'acceptation, observabilité, déploiement ; jalon J3"),
    "S7": ("2027-03-26", "Charge, audit, plan de remédiation ; jalon J4"),
    "S8": ("2027-04-02", "Support, vidéo de secours, répétitions ; jalon J5"),
}

LABELS = {
    "story": ("1d76db", "User story de l'espace de troc"),
    "task": ("0e8a16", "Tâche du backlog (Txx)"),
    "niveau:N1": ("c2e0c6", "Complexité 0-2, Haiku, relecture orchestrateur"),
    "niveau:N2": ("fbca04", "Complexité 3-5, Sonnet, + lecture du diff par le Lead Dev"),
    "niveau:N3": ("d93f0b", "Complexité 6-8, Opus, second avis N3 + gate Lead Dev"),
    "niveau:H": ("5319e7", "Tâche humaine (Lead Dev)"),
    **{f"phase:{p}": ("bfdadc", d) for p, d in {
        "0": "Phase 0 : cadrage",
        "1": "Phase 1 : structuration du processus",
        "2": "Phase 2 : développement et déploiement",
        "3": "Phase 3 : remédiation",
        "F": "Phase F : soutenance",
    }.items()},
    **{f"agent:{a}": ("ededed", f"Pris en charge par {a}") for a in (
        "agent-archi", "agent-dev", "agent-devops", "agent-secu", "agent-qualite",
        "agent-doc", "orchestrateur", "lead-dev",
    )},
}


def gh(*args: str, payload: dict | None = None) -> object:
    cmd = ["gh", "api", *args]
    if payload is not None:
        cmd += ["--input", "-"]
    out = subprocess.run(
        cmd, input=json.dumps(payload) if payload is not None else None,
        capture_output=True, text=True, check=True,
    ).stdout
    return json.loads(out) if out.strip() else None


def paged(path: str) -> list[dict]:
    items, page = [], 1
    while True:
        sep = "&" if "?" in path else "?"
        batch = gh(f"{path}{sep}per_page=100&page={page}")
        items += batch
        if len(batch) < 100:
            return items
        page += 1


def body_for(row: dict) -> str:
    niveau = row["niveau"]
    revue = {
        "N1": "relecture de l'orchestrateur",
        "N2": "revue orchestrateur + lecture du diff par le Lead Dev",
        "N3": "second avis d'un agent N3 contradicteur + gate Lead Dev",
        "H": "tâche humaine",
    }[niveau]
    return (
        f"**Livrable** : {row['livrable']}\n"
        f"**Phase** : {row['phase']}\n"
        f"**Sprint** : {row['sprint']}\n"
        f"**Niveau** : {niveau} ({revue})\n"
        f"**Pris en charge par** : {row['agent']}\n\n"
        "Source : `docs/backlog/backlog.csv` et le doc de gestion de projet. "
        "Le score de complexité détaillé et les critères d'acceptation sont complétés "
        "à la planification du sprint (Definition of Ready)."
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--repo", required=True, help="OWNER/REPO")
    parser.add_argument("--dry-run", action="store_true", help="affiche sans rien créer")
    args = parser.parse_args()
    base = f"repos/{args.repo}"

    with CSV_PATH.open(encoding="utf-8") as fh:
        rows = list(csv.DictReader(fh, delimiter=";"))

    def create(kind: str, name: str, path: str, payload: dict) -> dict | None:
        print(f"+ {kind} {name}")
        return None if args.dry_run else gh(path, "-X", "POST", payload=payload)

    existing_labels = {l["name"] for l in paged(f"{base}/labels")}
    for name, (color, desc) in LABELS.items():
        if name not in existing_labels:
            create("label", name, f"{base}/labels",
                   {"name": name, "color": color, "description": desc})

    milestones = {m["title"]: m["number"] for m in paged(f"{base}/milestones?state=all")}
    for sprint, (due, desc) in SPRINTS.items():
        if sprint not in milestones:
            created = create("jalon", sprint, f"{base}/milestones",
                             {"title": sprint, "description": desc,
                              "due_on": f"{due}T18:00:00Z"})
            milestones[sprint] = created["number"] if created else -1

    titles = {i["title"].split(" - ")[0] for i in paged(f"{base}/issues?state=all")
              if "pull_request" not in i}
    for row in rows:
        if row["id"] in titles:
            continue
        create("issue", row["id"], f"{base}/issues", {
            "title": f"{row['id']} - {row['titre']}",
            "body": body_for(row),
            "labels": [row["type"], f"niveau:{row['niveau']}", f"phase:{row['phase']}",
                       f"agent:{row['agent']}"],
            "milestone": milestones[row["sprint"]],
        })
    return 0


if __name__ == "__main__":
    sys.exit(main())
