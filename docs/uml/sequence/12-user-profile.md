# Profil utilisateur et gestion du compte

## 1. Consulter et modifier son profil

```mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Gateway
    participant AUTH as Auth Service
    participant DB as Auth DB
    U->>FE: Ouvre Mon profil
    FE->>GW: GET /users/me
    GW->>AUTH: Route + JWT
    AUTH->>DB: SELECT user par subject JWT
    DB-->>AUTH: Profil
    AUTH-->>FE: 200 + profil
    U->>FE: Modifie nom/prénom/avatar autorisé
    FE->>GW: PATCH /users/me
    GW->>AUTH: Update profile
    AUTH->>DB: Valide champs + UPDATE
    alt Données invalides
        AUTH-->>FE: 400 Validation error
    else Profil mis à jour
        AUTH-->>FE: 200 + profil actualisé
    end
```

## 2. Changer son mot de passe

```mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Gateway
    participant AUTH as Auth Service
    participant DB as Auth DB
    U->>FE: Saisit ancien et nouveau mot de passe
    FE->>GW: POST /users/me/change-password
    GW->>AUTH: Change password + JWT
    AUTH->>DB: Charge password_hash
    AUTH->>AUTH: Vérifie ancien mot de passe + politique sécurité
    alt Ancien mot de passe incorrect / nouveau invalide
        AUTH-->>FE: 400 / 401
    else Valide
        AUTH->>AUTH: Hash nouveau mot de passe
        AUTH->>DB: UPDATE password_hash + révoque refresh tokens
        AUTH-->>FE: 204 Password changed
    end
```
