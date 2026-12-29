# Projets et membres d'équipe

## 1. Créer un projet Scrum

```mermaid
sequenceDiagram
    autonumber
    actor PO as Product Owner / Scrum Master
    participant FE as React App
    participant GW as Gateway
    participant ORG as Gestion Service
    participant PS as Project Service
    participant DB as Project DB
    participant MQ as RabbitMQ
    PO->>FE: Saisit nom, objectif et dates du projet
    FE->>GW: POST /projects
    GW->>PS: CreateProject + JWT
    PS->>ORG: Vérifie membership organisation et rôle PO/SM
    ORG-->>PS: ALLOW / DENY
    alt Pas de permission ou organisation invalide
        PS-->>FE: 403 / 422
    else Autorisé
        PS->>DB: INSERT project(organizationId, createdBy)
        PS->>DB: INSERT project_member(creator, role)
        PS->>DB: COMMIT
        PS-->>MQ: ProjectCreated
        PS-->>FE: 201 + projectId
    end
```

## 2. Ajouter un membre au projet après acceptation

```mermaid
sequenceDiagram
    autonumber
    participant ORG as Gestion Service
    participant MQ as RabbitMQ
    participant PS as Project Service
    participant DB as Project DB
    ORG-->>MQ: ProjectInvitationAccepted(projectId, userId)
    MQ-->>PS: Consume event (idempotent)
    PS->>PS: Vérifie eventId déjà traité
    PS->>DB: Vérifie projet et absence de membre
    alt Projet actif et membre absent
        PS->>DB: INSERT project_member
        PS->>DB: COMMIT
        PS-->>MQ: ProjectMemberAdded
    else Déjà membre / projet fermé / données incohérentes
        PS->>PS: Ignore idempotemment ou journalise l'échec
    end
```

## 3. Consulter, modifier ou archiver un projet

```mermaid
sequenceDiagram
    autonumber
    actor U as Membre projet
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    U->>FE: Ouvre projet ou demande modification
    FE->>GW: GET/PATCH /projects/{id}
    GW->>PS: Forward request + JWT
    PS->>DB: Vérifie project membership et rôle
    alt Non membre / permission insuffisante
        PS-->>FE: 403 / 404
    else Membre autorisé
        alt Consultation
            PS->>DB: SELECT project details
            DB-->>PS: Project
            PS-->>FE: 200 + details
        else Modification ou archivage
            PS->>DB: UPDATE champs autorisés / status=ARCHIVED
            PS->>DB: INSERT audit event si requis
            PS-->>FE: 200 + updated project
        end
    end
```
