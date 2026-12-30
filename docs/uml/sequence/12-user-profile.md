# Profil utilisateur — séquences alignées sur les Controllers

> Les chemins ci-dessous correspondent aux mappings actuels de UserController et UserImageController. Les changements de mot de passe ne sont pas implémentés dans le code actuel.

## 1. Consulter son profil

~~~mermaid
sequenceDiagram
    actor U as Utilisateur
    participant FE as Frontend
    participant GW as API Gateway
    participant C as UserController
    participant S as UserService
    participant DB as MariaDB
    U->>FE: Ouvre Mon profil
    FE->>GW: GET /api/v1/users/me + JWT
    GW->>C: Route authentifiée
    C->>C: Lire JWT subject (UUID)
    C->>S: findUserById(userId)
    S->>DB: SELECT users
    DB-->>S: User
    S-->>C: UserResponse
    C-->>FE: 200 GlobalResponse
~~~

## 2. Modifier son profil

~~~mermaid
sequenceDiagram
    actor U as Utilisateur
    participant FE as Frontend
    participant GW as API Gateway
    participant C as UserController
    participant S as UserService
    participant DB as MariaDB
    U->>FE: Modifie prénom, nom ou email
    FE->>GW: PUT /api/v1/users/{id} + JWT
    GW->>C: UpdateUserRequest
    C->>C: Vérifier id == JWT subject
    alt ID différent
        C-->>FE: 403 Forbidden
    else Propriétaire du profil
        C->>S: updateUser(id, request)
        S->>DB: Vérifier email unique puis UPDATE
        DB-->>S: User mis à jour
        S-->>C: UserResponse
        C-->>FE: 200 GlobalResponse
    end
~~~

## 3. Avatar / image de profil

~~~mermaid
sequenceDiagram
    actor U as Utilisateur
    participant FE as Frontend
    participant GW as API Gateway
    participant C as UserImageController
    participant S as UserImageService
    participant DB as MariaDB
    participant FS as LocalImageStorageService
    U->>FE: Sélectionne une image
    FE->>GW: POST /api/v1/users/me/image (multipart file) + JWT
    GW->>C: Upload
    C->>S: upload(userId, file)
    S->>FS: Valider type/taille et stocker fichier
    FS-->>S: Chemin relatif
    S->>DB: Insert/update user_images
    DB-->>S: UserImage
    S-->>C: UserImageResponse
    C-->>FE: 200 GlobalResponse
    FE->>GW: GET /api/v1/users/me/image/file + JWT
    GW->>C: Demande fichier
    C->>S: getImageFile(userId)
    S->>DB: Trouver UserImage
    S->>FS: Charger fichier
    FS-->>C: Resource
    C-->>FE: Image avec Content-Type détecté
~~~

## 4. Endpoints de gestion de compte non présents

Le code actuel ne déclare pas de route change-password. La route `PATCH /api/v1/users/me` n'existe pas non plus : la modification passe par `PUT /api/v1/users/{id}` et le Controller vérifie que l'ID correspond à l'utilisateur authentifié.
