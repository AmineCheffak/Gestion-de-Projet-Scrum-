# Tasks et historique professionnel

## 1. Créer et assigner une tâche

```mermaid
sequenceDiagram
    autonumber
    actor U as PO / SM / Developer autorisé
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant ORG as Gestion Service
    participant DB as Project DB
    U->>FE: Crée tâche et choisit responsable
    FE->>GW: POST /tasks
    GW->>PS: CreateTask + JWT
    PS->>ORG: Vérifie que responsable est membre actif organisation
    ORG-->>PS: Membership status
    PS->>DB: Vérifie project membership et sprint/backlog relation
    alt Responsable non membre / projet incohérent / accès refusé
        PS-->>FE: 403 / 422
    else Valide
        PS->>DB: INSERT task(status=TODO)
        PS->>DB: INSERT task_history(CREATED)
        PS-->>FE: 201 + task
    end
```

## 2. Modifier statut, priorité ou responsable

```mermaid
sequenceDiagram
    autonumber
    actor D as Developer / membre projet
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    participant MQ as RabbitMQ
    D->>FE: Change statut/priorité/assignation
    FE->>GW: PATCH /tasks/{id}
    GW->>PS: UpdateTask + JWT
    PS->>DB: Charge task + vérifie rôle et transition
    alt Accès refusé / transition invalide
        PS-->>FE: 403 / 409
    else Valide
        PS->>DB: BEGIN
        PS->>DB: UPDATE task
        PS->>DB: INSERT task_history(oldValue,newValue,actor)
        PS->>DB: COMMIT
        PS-->>MQ: TaskUpdated
        PS-->>FE: 200 + task mise à jour
    end
```

## 3. Consulter l'historique professionnel

```mermaid
sequenceDiagram
    autonumber
    actor U as Membre autorisé
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    U->>FE: Ouvre activité d'un projet ou d'une tâche
    FE->>GW: GET /tasks/{id}/history
    GW->>PS: Route + JWT
    PS->>DB: Vérifie accès au projet
    alt Pas d'accès
        PS-->>FE: 403 / 404
    else Autorisé
        PS->>DB: SELECT task_history ORDER BY changed_at
        DB-->>PS: Historique paginé
        PS-->>FE: 200 + activity timeline
    end
```
