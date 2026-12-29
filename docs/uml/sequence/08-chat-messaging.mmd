# Messagerie, canaux et chat projet

## 1. Ouvrir une conversation privée et envoyer un message

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor A as Expéditeur
    actor B as Destinataire
    participant FE as React App
    participant GW as Gateway
    participant CHAT as Chat Service (Express)
    participant DB as Chat DB
    participant WS as Socket.IO
    participant MQ as RabbitMQ
    A->>FE: Ouvre conversation privée
    FE->>GW: POST /chat/conversations
    GW->>CHAT: Create/open conversation + JWT
    CHAT->>DB: Vérifie participants autorisés
    CHAT->>DB: Crée ou récupère conversation
    CHAT-->>FE: conversationId
    A->>FE: Envoie message
    FE->>WS: Socket.IO sendMessage(conversationId, content)
    WS->>CHAT: Authenticated event
    CHAT->>DB: Vérifie membership + persiste message
    alt Pas participant / contenu invalide
        CHAT-->>WS: error ack (403/400)
        WS-->>FE: Message non envoyé
    else Persisté
        CHAT-->>WS: messageCreated
        WS-->>FE: Ack envoyé
        WS-->>B: Diffuse message aux participants autorisés
        CHAT-->>MQ: MessageCreated (option notification)
    end
```

## 2. Créer un canal public ou privé

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Membre projet autorisé
    participant FE as React App
    participant GW as Gateway
    participant CHAT as Chat Service
    participant PS as Project Service
    participant DB as Chat DB
    U->>FE: Crée canal (nom, visibilité)
    FE->>GW: POST /projects/{id}/channels
    GW->>CHAT: CreateChannel + JWT
    CHAT->>PS: Vérifie appartenance et droit de créer canal
    PS-->>CHAT: ALLOW / DENY
    alt Refusé / nom déjà utilisé
        CHAT-->>FE: 403 / 409
    else Autorisé
        CHAT->>DB: INSERT channel(visibility=PUBLIC/PRIVATE)
        CHAT->>DB: Ajoute créateur comme participant/admin
        CHAT-->>FE: 201 + channelId
    end
```

## 3. Rejoindre / quitter un canal

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Employé
    participant FE as React App
    participant GW as Gateway
    participant CHAT as Chat Service
    participant DB as Chat DB
    U->>FE: Demande accès au canal
    FE->>GW: POST /channels/{id}/join
    GW->>CHAT: Join channel + JWT
    CHAT->>DB: Lit visibilité et membership
    alt Public et membre organisation/projet
        CHAT->>DB: INSERT participant
        CHAT-->>FE: 200 Joined
    else Privé sans invitation / non membre
        CHAT-->>FE: 403 Forbidden
    end
    Note over U,DB: Quitter: DELETE /channels/{id}/members/me après contrôle des règles.
```

## 4. Chat de projet

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Membre projet
    participant FE as React App
    participant GW as Gateway
    participant CHAT as Chat Service
    participant PS as Project Service
    participant DB as Chat DB
    participant WS as Socket.IO
    U->>FE: Ouvre chat du projet
    FE->>GW: GET /projects/{id}/chat
    GW->>CHAT: Resolve project room
    CHAT->>PS: Vérifie project membership
    PS-->>CHAT: ALLOW / DENY
    alt Non membre
        CHAT-->>FE: 403
    else Membre
        CHAT->>DB: Charge room + messages paginés
        CHAT-->>FE: 200 + messages
        FE->>WS: Join project room (JWT)
        WS->>CHAT: Vérifie membership avant join
        CHAT-->>WS: Room joined
    end
```
