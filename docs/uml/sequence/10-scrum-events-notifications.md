# Événements Scrum et notifications

## 1. Créer un événement Scrum (Planning, Daily, Review, Retrospective)

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor SM as Scrum Master
    participant FE as React App
    participant GW as Gateway
    participant MEET as Meeting Service
    participant PS as Project Service
    participant DB as Meeting DB
    participant MQ as RabbitMQ
    SM->>FE: Crée événement Scrum lié au projet/sprint
    FE->>GW: POST /scrum-events
    GW->>MEET: Create Scrum event + JWT
    MEET->>PS: Vérifie projet, sprint et membership
    PS-->>MEET: Project/Sprint validation
    alt Référence invalide / permission refusée
        MEET-->>FE: 403 / 422
    else Valide
        MEET->>DB: INSERT meeting(type, projectId, sprintId)
        MEET-->>MQ: ScrumEventScheduled
        MEET-->>FE: 201 + event
    end
```

## 2. Produire et consommer une notification métier

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    participant S as Service métier (Project/Gestion/Chat)
    participant DB as DB du service source
    participant MQ as RabbitMQ
    participant NS as Notification Service
    participant NDB as Notification DB
    participant SMTP as SMTP
    participant FE as React App
    participant WS as Socket.IO / Push channel
    S->>DB: Transaction métier + outbox event
    DB-->>S: Commit
    S-->>MQ: Publie event (outbox publisher)
    MQ-->>NS: Consume event (retry + DLQ)
    NS->>NDB: Vérifie eventId idempotent + préférences
    alt Notification désactivée / non applicable
        NS->>NDB: Enregistre résultat / ignore selon policy
    else Notification activée
        NS->>NDB: INSERT notification(unread)
        opt E-mail configuré pour cet événement
            NS->>SMTP: Envoie e-mail
            SMTP-->>NS: Accepted / failed
        end
        NS->>WS: Émet notification à userId authentifié
        WS-->>FE: Notification temps réel
    end
```

## 3. Consulter et marquer une notification comme lue

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Gateway
    participant NS as Notification Service
    participant DB as Notification DB
    U->>FE: Ouvre centre de notifications
    FE->>GW: GET /notifications
    GW->>NS: Request + JWT
    NS->>DB: SELECT WHERE user_id=currentUser
    DB-->>NS: Notifications paginées
    NS-->>FE: 200 + liste
    U->>FE: Clique notification
    FE->>GW: PATCH /notifications/{id}/read
    GW->>NS: Mark read + JWT
    NS->>DB: UPDATE uniquement si user_id=currentUser
    NS-->>FE: 204 / 404
```
