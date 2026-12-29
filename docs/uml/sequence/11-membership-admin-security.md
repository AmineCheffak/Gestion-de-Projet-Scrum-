# Administration, départ employé et sécurité

## 1. Retirer un employé d'une organisation

```mermaid
sequenceDiagram
    autonumber
    actor A as Company Admin
    participant FE as React App
    participant GW as API Gateway
    participant ORG as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    participant PS as Project Service
    participant CHAT as Chat Service

    A->>FE: Retire un employé de l'organisation
    FE->>GW: DELETE /organizations/{id}/members/{userId}
    GW->>ORG: Demande de retrait avec JWT
    ORG->>DB: Vérifie permission et membership

    alt Permission insuffisante
        ORG-->>GW: 403 Forbidden
        GW-->>FE: 403 Forbidden
    else Membre introuvable
        ORG-->>GW: 404 Not Found
        GW-->>FE: 404 Not Found
    else Dernier owner de l'organisation
        ORG-->>GW: 409 Conflict
        GW-->>FE: 409 Conflict
    else Retrait autorisé
        ORG->>DB: Met à jour le membership en REMOVED
        ORG->>DB: Commit transaction
        ORG->>MQ: Publie MembershipRemoved
        MQ-->>PS: MembershipRemoved event
        PS->>PS: Révoque les accès aux projets selon la policy
        MQ-->>CHAT: MembershipRemoved event
        CHAT->>CHAT: Révoque les accès aux canaux et rooms
        ORG-->>GW: 200 Membership retirée
        GW-->>FE: 200 Membership retirée
    end

    Note over ORG,CHAT: Le compte Auth et l'historique professionnel sont conservés. Seul l'accès à l'organisation est retiré.
```

## 2. Master Admin gère une organisation

```mermaid
sequenceDiagram
    autonumber
    actor MA as Master Admin
    participant FE as React App
    participant GW as API Gateway
    participant AUTH as Auth Service
    participant ORG as Gestion Service
    participant DB as Gestion DB

    MA->>FE: Ouvre la console d'administration
    FE->>GW: PATCH /admin/organizations/{id}
    GW->>AUTH: Vérifie identité et rôle Master Admin
    AUTH-->>GW: Résultat de vérification

    alt Identité invalide ou rôle insuffisant
        GW-->>FE: 403 Forbidden
    else Accès autorisé
        GW->>ORG: Transmet la demande d'administration
        ORG->>DB: Vérifie l'organisation et l'action

        alt Organisation introuvable
            ORG-->>GW: 404 Not Found
            GW-->>FE: 404 Not Found
        else Action interdite
            ORG-->>GW: 403 Forbidden
            GW-->>FE: 403 Forbidden
        else Action autorisée
            ORG->>DB: Suspend, reactivate ou update metadata
            ORG->>DB: Enregistre l'Audit Log
            ORG-->>GW: 200 avec le nouvel état
            GW-->>FE: 200 avec le nouvel état
        end
    end

    Note over MA,DB: Le rôle Master Admin ne donne pas automatiquement accès au contenu des messages privés.
```

## 3. Refus d'accès à une ressource d'une autre entreprise

```mermaid
sequenceDiagram
    autonumber
    actor U as Employé organisation A
    participant FE as React App
    participant GW as API Gateway
    participant S as Service métier
    participant ORG as Gestion Service
    participant DB as Service DB

    U->>FE: Tente d'ouvrir une ressource de l'organisation B
    FE->>GW: GET /organizations/B/projects/{id}
    GW->>S: Requête avec JWT userId
    S->>ORG: Vérifie membership de userId dans B
    ORG-->>S: DENY

    alt Accès refusé
        S-->>GW: 403 Forbidden
        GW-->>FE: Accès refusé
    else Accès autorisé
        S->>DB: Recherche la ressource autorisée
        DB-->>S: Données de la ressource
        S-->>GW: 200 avec les données
        GW-->>FE: 200 avec les données
    end

    Note over S,DB: Aucune requête de données tenant B ne doit être exécutée avant la vérification des permissions.
```
