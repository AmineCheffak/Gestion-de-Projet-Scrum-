# Réunions, audio/vidéo et partage d'écran

## 1. Planifier une réunion Scrum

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
    SM->>FE: Planifie Planning / Daily / Review / Retrospective
    FE->>GW: POST /meetings
    GW->>MEET: CreateMeeting + JWT
    MEET->>PS: Vérifie rôle et appartenance au projet
    PS-->>MEET: ALLOW / DENY
    alt Non autorisé / date invalide
        MEET-->>FE: 403 / 400
    else Autorisé
        MEET->>DB: INSERT meeting + participants
        MEET->>DB: COMMIT
        MEET-->>MQ: MeetingScheduled
        MEET-->>FE: 201 + meetingId
    end
```

## 2. Rejoindre un appel audio/vidéo

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Participant
    participant FE as React App
    participant GW as Gateway
    participant MEET as Meeting Service
    participant DB as Meeting DB
    participant LK as LiveKit / WebRTC
    U->>FE: Clique Rejoindre
    FE->>GW: POST /meetings/{id}/join
    GW->>MEET: Join request + JWT
    MEET->>DB: Vérifie réunion, horaire et participant autorisé
    alt Participant non autorisé / réunion terminée
        MEET-->>FE: 403 / 410
    else Autorisé
        MEET->>LK: Crée token participant limité à la room
        LK-->>MEET: Room token
        MEET->>DB: Enregistre joined_at
        MEET-->>FE: Token + room configuration
        FE->>LK: Connecte audio/vidéo
        LK-->>FE: Media tracks / participant state
    end
```

## 3. Partager / arrêter le partage d'écran

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Participant
    participant FE as React App
    participant LK as LiveKit / WebRTC
    participant MEET as Meeting Service
    U->>FE: Clique Partager écran
    FE->>FE: Demande autorisation navigateur
    alt Permission refusée / partage indisponible
        FE-->>U: Affiche erreur et conserve l'appel
    else Permission accordée
        FE->>LK: Publie screen-share track
        LK-->>FE: Track publié
        LK-->>MEET: Webhook track published (si activé)
        MEET->>MEET: Met à jour état participant si requis
        FE-->>U: Affiche indicateur de partage
        U->>FE: Arrête le partage
        FE->>LK: Unpublish screen-share track
    end
```

## 4. Quitter ou terminer une réunion

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Participant / organisateur
    participant FE as React App
    participant GW as Gateway
    participant MEET as Meeting Service
    participant LK as LiveKit
    participant DB as Meeting DB
    U->>FE: Quitter ou terminer réunion
    FE->>GW: POST /meetings/{id}/leave-or-end
    GW->>MEET: Request + JWT
    MEET->>DB: Vérifie participant et droit d'organisateur
    alt Terminer sans droit
        MEET-->>FE: 403
    else Quitter
        MEET->>LK: Déconnecte participant
        MEET->>DB: Enregistre left_at
        MEET-->>FE: 200 Left
    else Organisateur termine
        MEET->>LK: Ferme room / retire participants
        MEET->>DB: UPDATE meeting status=ENDED
        MEET-->>FE: 200 Ended
    end
```
