# Administration, départ employé et sécurité

## 1. Retirer un employé d'une organisation

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor A as Company Admin / rôle autorisé
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    participant PS as Project Service
    participant CHAT as Chat Service
    A->>FE: Retire employé de l'organisation
    FE->>GW: DELETE /organizations/{id}/members/{userId}
    GW->>ORG: Remove membership + JWT
    ORG->>DB: Vérifie permission et membership
    alt Dernier owner / permission insuffisante / membre absent
        ORG-->>FE: 403 / 409 / 404
    else Retrait autorisé
        ORG->>DB: UPDATE membership status=REMOVED, ended_at=now()
        ORG->>DB: COMMIT
        ORG-->>MQ: MembershipRemoved(userId, organizationId)
        MQ-->>PS: Consomme event
        PS->>PS: Retire accès projet selon policy
        MQ-->>CHAT: Consomme event
        CHAT->>CHAT: Révoque accès canaux/rooms de l'organisation
        ORG-->>FE: 200 Membership retirée
    end
    Note over ORG,CHAT: Le compte Auth et l'historique professionnel sont conservés ; seul l'accès tenant est retiré.
```

## 2. Master Admin gère une organisation

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor MA as Master Admin
    participant FE as React App
    participant GW as Gateway
    participant AUTH as Auth Service
    participant ORG as Gestion Service
    participant DB as Gestion DB
    MA->>FE: Ouvre console d'administration
    FE->>GW: GET/PATCH /admin/organizations/{id}
    GW->>AUTH: Valide identité et rôle global Master Admin
    AUTH-->>GW: Role verified
    GW->>ORG: Admin organization operation
    ORG->>DB: Vérifie action autorisée et écrit audit log
    alt Action interdite / organisation introuvable
        ORG-->>FE: 403 / 404
    else Action autorisée
        ORG->>DB: Suspend / reactivate / update metadata
        ORG-->>FE: 200 + état
    end
    Note over MA,DB: L'administration globale ne donne pas automatiquement accès au contenu des messages privés.
```

## 3. Refus d'accès à une ressource d'une autre entreprise

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Employé organisation A
    participant FE as React App
    participant GW as Gateway
    participant S as Service métier
    participant ORG as Gestion Service
    participant DB as Service DB
    U->>FE: Tente d'ouvrir ressource de organisation B
    FE->>GW: GET /organizations/B/projects/{id}
    GW->>S: Request + JWT(userId)
    S->>ORG: CheckMembership(userId, B)
    ORG-->>S: DENY
    S-->>GW: 403 Forbidden (sans divulguer données)
    GW-->>FE: Accès refusé
    Note over S,DB: Aucun query de données tenant B ne doit être exécuté avant autorisation.
```
