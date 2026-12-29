# Organisations et espaces de travail

## 1. Créer une organisation

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur authentifié
    participant FE as React App
    participant GW as Gateway
    participant AUTH as Auth Service
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    participant NS as Notification Service
    U->>FE: Saisit les informations organisation
    FE->>GW: POST /organizations
    GW->>AUTH: Valide JWT / identité
    AUTH-->>GW: userId
    GW->>ORG: CreateOrganization(command, userId)
    ORG->>ORG: Valide données et règle de création
    ORG->>DB: BEGIN + INSERT organization
    ORG->>DB: INSERT membership(userId, OWNER/ADMIN)
    ORG->>DB: COMMIT
    ORG-->>GW: Organization créée
    GW-->>FE: 201 + organizationId
    opt Notification de création
        ORG-->>MQ: OrganizationCreated
        MQ-->>NS: Consume event
        NS->>NS: Crée notification
    end
```

## 2. Consulter et modifier l'espace de travail

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Membre
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    U->>FE: Ouvre espace organisation
    FE->>GW: GET /organizations/{id}
    GW->>ORG: Requête + JWT claims
    ORG->>DB: Vérifie membership active
    alt Pas membre / organisation inactive
        DB-->>ORG: Aucun accès
        ORG-->>FE: 403 Forbidden / 404
    else Accès autorisé
        ORG->>DB: Lit informations organisation
        DB-->>ORG: Organization data
        ORG-->>FE: 200 + workspace
    end
    opt Modification par rôle autorisé
        U->>FE: Modifie paramètres
        FE->>GW: PATCH /organizations/{id}
        GW->>ORG: Transmet commande
        ORG->>DB: Vérifie permission + UPDATE
        ORG-->>FE: 200 / 403
    end
```

## 3. Isolation multi-tenant et contrôle des permissions

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Gateway
    participant S as Service métier
    participant ORG as Gestion Service (interne)
    participant DB as Database du service
    U->>FE: Demande ressource avec organizationId
    FE->>GW: GET /resource?organizationId=A
    GW->>S: Forward JWT + request
    S->>ORG: Vérifie membership et permission (userId, A, action)
    ORG-->>S: Decision ALLOW / DENY
    alt DENY ou tenant non concordant
        S-->>GW: 403 Forbidden
        GW-->>FE: Accès refusé
    else ALLOW
        S->>DB: Query avec organizationId=A obligatoire
        DB-->>S: Données tenant A uniquement
        S-->>GW: 200 + résultat
        GW-->>FE: Résultat autorisé
    end
    Note over S,DB: Ne jamais faire confiance au tenantId envoyé par le client seul.
```
