# Product Backlog

## 1. Créer / modifier / supprimer un élément du Product Backlog

```mermaid
sequenceDiagram
    autonumber
    actor PO as Product Owner
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    PO->>FE: Ajoute ou modifie User Story / Bug / Item
    FE->>GW: POST/PATCH/DELETE /projects/{id}/backlog-items
    GW->>PS: Route + JWT
    PS->>PS: Vérifie membership et permission PO
    alt Permission refusée / données invalides
        PS-->>FE: 403 / 400
    else Autorisé
        PS->>DB: INSERT/UPDATE/soft delete backlog_item
        DB-->>PS: Commit
        PS-->>FE: 200 / 201 / 204
    end
```

## 2. Prioriser et réordonner le backlog

```mermaid
sequenceDiagram
    autonumber
    actor PO as Product Owner
    participant FE as React App
    participant GW as Gateway
    participant PS as Project Service
    participant DB as Project DB
    PO->>FE: Glisse un item et change priorité
    FE->>GW: PATCH /backlog-items/reorder
    GW->>PS: Reorder command
    PS->>DB: Vérifie projet + rôle PO + items du même projet
    alt Items invalides / accès refusé
        PS-->>FE: 403 / 422
    else Valide
        PS->>DB: Transaction: met à jour priority/order
        PS-->>FE: 200 + backlog trié
    end
```
