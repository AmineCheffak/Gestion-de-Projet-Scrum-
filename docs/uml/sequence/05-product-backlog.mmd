# Product Backlog

## 1. Créer / modifier / supprimer un élément du Product Backlog

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor PO as Product Owner
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    PO->>FE: Ajoute ou modifie User Story / Bug / Item
    FE->>GW: POST/PATCH/DELETE /projects/{id}/backlog-items
    GW->>PS: Route + JWT
    PS->>PS: Vérifie membership et permission PO
    alt Permission refusée / données invalides
        PS-->>FE: 403 / 400
    else Autorisé
        PS->>DB: INSERT/UPDATE/soft delete backlog_item
        DB-->>PS: Commit
        PS-->>FE: 200 / 201 / 204
    end
```

## 2. Prioriser et réordonner le backlog

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor PO as Product Owner
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    PO->>FE: Glisse un item et change priorité
    FE->>GW: PATCH /backlog-items/reorder
    GW->>PS: Reorder command
    PS->>DB: Vérifie projet + rôle PO + items du même projet
    alt Items invalides / accès refusé
        PS-->>FE: 403 / 422
    else Valide
        PS->>DB: Transaction: met à jour priority/order
        PS-->>FE: 200 + backlog trié
    end
```
