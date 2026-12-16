# Organisation par orchestrateur IA

Résumé opérationnel ; la référence est `CLAUDE.md` à la racine.

```mermaid
flowchart LR
    LD[Lead Dev<br/>humain] -->|besoin, arbitrage| O[Orchestrateur<br/>Opus]
    O -->|score 0-8 → niveau| R{Routage}
    R -->|N1 0-2| H[Haiku]
    R -->|N2 3-5| S[Sonnet]
    R -->|N3 6-8| P[Opus]
    H & S & P --> SA[Sous-agents<br/>archi · dev · devops · sécu · qualité · doc]
    SA -->|livrable + hypothèses| O
    O -->|PR| CI[CI GitHub Actions]
    CI -->|verte| G{Gate}
    G -->|N2/N3| LD
    G -. 2 rejets : +1 niveau .-> R
```

| Sous-agent | Fichier | Modèle par défaut | Niveaux |
|---|---|---|---|
| agent-archi | `.claude/agents/agent-archi.md` | Opus | N3 |
| agent-dev | `.claude/agents/agent-dev.md` | Sonnet | N1-N3 |
| agent-devops | `.claude/agents/agent-devops.md` | Sonnet | N1-N3 |
| agent-sécu | `.claude/agents/agent-secu.md` | Opus | N2-N3 |
| agent-qualité | `.claude/agents/agent-qualite.md` | Sonnet | N2-N3 |
| agent-doc | `.claude/agents/agent-doc.md` | Haiku | N1-N2 |
