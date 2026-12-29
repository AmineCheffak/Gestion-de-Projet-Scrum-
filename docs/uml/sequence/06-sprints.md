# Sprints

## 1. Créer et planifier un Sprint

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor PO as Product Owner / Scrum Master
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    PO->>FE: Crée Sprint, Goal, dates
    FE->>GW: POST /projects/{id}/sprints
    GW->>PS: CreateSprint + JWT
    PS->>DB: Vérifie rôle projet + dates + chevauchement
    alt Dates invalides / permission refusée
        PS-->>FE: 400 / 403 / 409
    else Valide
        PS->>DB: INSERT sprint(status=PLANNED)
        PS-->>FE: 201 + sprintId
    end
```

## 2. Ajouter des éléments au Sprint Backlog

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor SM as Scrum Master / rôle autorisé
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    SM->>FE: Sélectionne backlog items pour sprint
    FE->>GW: POST /sprints/{id}/items
    GW->>PS: Add items
    PS->>DB: Vérifie projet commun, sprint PLANNED/ACTIVE et droits
    alt Item d'un autre projet / doublon / sprint fermé
        PS-->>FE: 409 / 422
    else Valide
        PS->>DB: INSERT sprint_backlog_items
        PS-->>FE: 200 + sprint backlog
    end
```

## 3. Démarrer / terminer un Sprint

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor SM as Scrum Master
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    participant MQ as RabbitMQ
    SM->>FE: Démarre ou termine le Sprint
    FE->>GW: PATCH /sprints/{id}/status
    GW->>PS: Transition request
    PS->>DB: Charge sprint + vérifie permission et transition
    alt Transition interdite / dates incohérentes
        PS-->>FE: 409 Conflict
    else Transition autorisée
        PS->>DB: UPDATE status + timestamps
        PS->>DB: COMMIT
        PS-->>MQ: SprintStarted / SprintCompleted
        PS-->>FE: 200 + état actualisé
    end
```
