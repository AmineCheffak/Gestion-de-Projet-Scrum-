# Membres d'organisation et rôles

## 1. Consulter la liste des membres

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor A as Company Admin / rôle autorisé
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    A->>FE: Ouvre liste des membres
    FE->>GW: GET /organizations/{id}/members
    GW->>ORG: Request + JWT
    ORG->>DB: Vérifie membership et permission de lecture
    alt Non autorisé
        ORG-->>FE: 403
    else Autorisé
        ORG->>DB: SELECT memberships + pagination
        DB-->>ORG: Membres et statuts
        ORG-->>FE: 200 + liste
    end
```

## 2. Modifier le rôle d'un membre

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor A as Company Admin / owner
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    A->>FE: Change rôle d'un membre
    FE->>GW: PATCH /organizations/{id}/members/{userId}/role
    GW->>ORG: Update role + JWT
    ORG->>DB: Vérifie rôle administrateur, cible et règle dernier owner
    alt Action interdite / conflit
        ORG-->>FE: 403 / 409
    else Autorisé
        ORG->>DB: UPDATE membership.role
        ORG->>DB: COMMIT
        ORG-->>MQ: MembershipRoleChanged
        ORG-->>FE: 200 + nouveau rôle
    end
```

## 3. Quitter soi-même une organisation

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Membre
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    U->>FE: Choisit Quitter l'organisation
    FE->>GW: POST /organizations/{id}/leave
    GW->>ORG: Leave request + JWT
    ORG->>DB: Vérifie membership et règle dernier owner
    alt Dernier owner / membership inactive
        ORG-->>FE: 409 Conflict
    else Quitter autorisé
        ORG->>DB: UPDATE membership status=LEFT
        ORG->>DB: COMMIT
        ORG-->>MQ: MembershipLeft
        ORG-->>FE: 200 + accès révoqué
    end
```
