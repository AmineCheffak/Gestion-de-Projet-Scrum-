# Invitations et adhésions

## 1. Envoyer une invitation par e-mail

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor SM as Scrum Master / rôle autorisé
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    participant NS as Notification Service
    participant SMTP as SMTP
    SM->>FE: Sélectionne employé et rôle projet
    FE->>GW: POST /invitations
    GW->>ORG: Invite(user/email, organizationId, projectId, role)
    ORG->>ORG: Vérifie JWT, rôle invitant et scope entreprise
    ORG->>DB: Vérifie membership active + doublon
    alt Non autorisé / employé hors organisation / invitation active existante
        ORG-->>FE: 403 / 409 / 422
    else Invitation possible
        ORG->>ORG: Génère token aléatoire, conserve son hash et expiry
        ORG->>DB: INSERT invitation(status=PENDING)
        ORG->>DB: COMMIT
        ORG-->>MQ: EmployeeInvited (invitationId, email, token sécurisé)
        MQ-->>NS: Consume EmployeeInvited
        NS->>SMTP: Envoie lien d'invitation
        SMTP-->>NS: Accepted / failure
        NS-->>ORG: Pas de transaction distribuée (retry/DLQ côté event)
        ORG-->>FE: 202 Invitation enregistrée
    end
```

## 2. Accepter une invitation

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor E as Employé invité
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    participant NS as Notification Service
    E->>FE: Ouvre lien et choisit Accepter
    FE->>GW: POST /invitations/accept (token)
    GW->>ORG: Route accept
    ORG->>ORG: Hash token et vérifie identité e-mail
    ORG->>DB: SELECT invitation FOR UPDATE
    alt Token invalide / expiré / déjà utilisé / révoqué
        ORG-->>FE: 400 / 410 / 409
    else Invitation valide
        ORG->>DB: UPDATE invitation = ACCEPTED
        ORG->>DB: INSERT/UPDATE membership active
        opt Invitation liée à un projet
            ORG->>MQ: MembershipAccepted / ProjectInvitationAccepted
        end
        ORG->>DB: COMMIT
        ORG-->>MQ: InvitationAccepted (after commit)
        MQ-->>NS: Consume event
        NS->>NS: Crée notification aux acteurs concernés
        ORG-->>FE: 200 Invitation acceptée
    end
```

## 3. Refuser / expirer / révoquer une invitation

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor E as Employé invité
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    E->>FE: Clique Refuser
    FE->>GW: POST /invitations/{id}/decline
    GW->>ORG: Decline invitation
    ORG->>DB: Charge invitation + vérifie token/identité/état
    alt Invitation non valide ou déjà traitée
        ORG-->>FE: 409 / 410
    else Invitation PENDING et non expirée
        ORG->>DB: UPDATE status=DECLINED, responded_at=now()
        ORG-->>FE: 200 Refus enregistré
    end
    Note over ORG,DB: Expiration automatique: job planifié passe PENDING expirées à EXPIRED.
    Note over ORG,DB: Révocation: acteur autorisé peut passer PENDING à REVOKED.
```
