# Auth Service — Architecture, API et tests

## 1. Rôle du microservice

Le `auth-service` est le composant chargé de l'identité et de la sécurité des utilisateurs. Il expose une API REST construite avec Java 21, Spring Boot, Spring Security et Spring Data JPA.

Ses responsabilités principales :
- inscription et authentification des utilisateurs ;
- émission et validation des JWT ;
- gestion des refresh tokens ;
- autorisation basée sur les rôles (`USER`, `ADMIN`) ;
- configuration et vérification de l'authentification à deux facteurs (2FA/TOTP) ;
- consultation et mise à jour du profil utilisateur ;
- gestion de l'image de profil.

> L'API Gateway est le point d'entrée de la plateforme. Le diagramme ci-dessous documente son rôle dans le parcours HTTP vers Auth Service. Les règles métier et les autorisations liées à l'utilisateur restent vérifiées par le microservice.

## 2. Architecture en couches

```mermaid
flowchart TB
    Client["Frontend / API Client"]
    Security["Spring Security<br/>JWT Resource Server"]
    Controller["REST Controllers"]
    Service["Business Services"]
    Repository["Spring Data Repositories"]
    DB[("MariaDB")]
    Storage[("File Storage<br/>Profile Images")]

    Client -->|"HTTP / JSON"| Security
    Security --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> DB
    Service --> Storage
    Service --> Controller
    Controller -->|"HTTP Response"| Client
```

| Couche | Responsabilité |
|---|---|
| `controller` | Reçoit les requêtes HTTP et retourne les réponses |
| `service` | Contient les règles métier et orchestre les opérations |
| `repository` | Accède aux données persistées |
| `entity` | Représente les entités de la base de données |
| `dto` | Définit les objets de requête et de réponse |
| `config` | Configure Spring Security et les composants techniques |
| `response` | Standardise les réponses et les erreurs |
| `storage` | Gère les fichiers téléversés |

Le contrôleur délègue le traitement au service ; le service utilise les repositories pour accéder à la base de données.

## 3. Flux d'inscription

Endpoint : `POST /api/v1/auth/register`

```mermaid
sequenceDiagram
    actor Client
    participant C as AuthController
    participant S as AuthService
    participant R as UserRepository
    participant DB as MariaDB

    Client->>C: POST /register + CreateUserRequest
    C->>C: Validation (@Valid)
    C->>S: register(request)
    S->>R: Vérifier l'existence de l'email
    R->>DB: Requête utilisateur
    DB-->>R: Résultat
    R-->>S: Résultat
    Note over S: Encoder le mot de passe avec BCrypt
    S->>R: Enregistrer le nouvel utilisateur
    R->>DB: INSERT
    DB-->>R: Utilisateur enregistré
    R-->>S: Entité utilisateur
    S-->>C: UserResponse
    C-->>Client: 201 Created
```

Le mot de passe doit être stocké sous forme de hash BCrypt, jamais en clair.

## 4. Flux de connexion

Endpoint : `POST /api/v1/auth/login`

```mermaid
sequenceDiagram
    actor Client
    participant C as AuthController
    participant S as AuthService
    participant R as UserRepository
    participant P as PasswordEncoder
    participant T as Token Services

    Client->>C: POST /login
    C->>S: login(request)
    S->>R: Rechercher par email
    R-->>S: Utilisateur
    S->>P: Vérifier le mot de passe
    P-->>S: Résultat de vérification
    alt Identifiants invalides
        S-->>C: Erreur d'authentification
        C-->>Client: Réponse d'erreur
    else 2FA activée
        S->>T: Créer un challenge
        T-->>S: Challenge token
        S-->>C: requiresTwoFactor = true
        C-->>Client: 200 OK + challenge
    else 2FA désactivée
        S->>T: Générer access token
        T-->>S: JWT
        S->>T: Créer refresh token
        T-->>S: Refresh token
        S-->>C: LoginResponse
        C-->>Client: 200 OK + tokens
    end
```

Le flux exact de génération des tokens et les règles d'expiration sont définis dans les services de token et la configuration.

## 5. Authentification à deux facteurs (2FA)

Le service expose les opérations de configuration 2FA sous `/api/v1/auth/2fa`. La vérification de challenge pendant le login est exposée sous `POST /api/v1/auth/2fa/verify`.

```mermaid
flowchart TD
    A["Login"] --> B{"2FA activée ?"}
    B -->|"Non"| C["Émettre les tokens"]
    B -->|"Oui"| D["Retourner un challenge"]
    D --> E["L'utilisateur saisit son code TOTP"]
    E --> F["POST /api/v1/auth/2fa/verify"]
    F --> G["Vérifier le challenge et le code"]
    G --> H{"Code valide ?"}
    H -->|"Non"| I["Refuser l'authentification"]
    H -->|"Oui"| C
    C --> J["Utilisateur authentifié"]
```

Opérations disponibles :
- `POST /api/v1/auth/2fa/setup` : préparer la configuration ;
- `POST /api/v1/auth/2fa/enable` : activer 2FA avec un code ;
- `POST /api/v1/auth/2fa/disable` : désactiver 2FA avec un code ;
- `POST /api/v1/auth/2fa/verify` : vérifier le challenge de connexion.

## 6. Validation JWT et autorisation

Les routes protégées utilisent Spring Security OAuth2 Resource Server pour valider les JWT. Le contrôleur reçoit le principal JWT et peut récupérer l'identifiant du compte depuis le claim `sub`.

```mermaid
flowchart TD
    A["Requête HTTP"] --> B{"Bearer token présent ?"}
    B -->|"Non"| C["401 Unauthorized"]
    B -->|"Oui"| D["Validation JWT"]
    D --> E{"JWT valide ?"}
    E -->|"Non"| C
    E -->|"Oui"| F["Lire identité et rôles"]
    F --> G{"Autorisation accordée ?"}
    G -->|"Non"| H["403 Forbidden"]
    G -->|"Oui"| I["Exécuter le Controller"]
    I --> J["Réponse API"]
```

- **401 Unauthorized** : authentification absente ou invalide.
- **403 Forbidden** : utilisateur authentifié, mais non autorisé.

Les endpoints annotés `@PreAuthorize("hasRole('ADMIN')")` sont réservés aux administrateurs. Le contrôleur utilisateur applique également des règles pour limiter l'accès au profil personnel, sauf pour l'administrateur.


## 7. API Gateway — point d'entrée de la plateforme

Le frontend ne doit pas appeler directement chaque microservice. Il envoie ses requêtes HTTP vers **Spring Cloud Gateway**, qui applique les politiques transversales puis route chaque requête vers le service propriétaire de la fonctionnalité.

~~~mermaid
flowchart LR
    FE["Frontend / Client"] -->|"HTTP / HTTPS"| GW["API Gateway<br/>Spring Cloud Gateway"]
    GW -->|"POST /api/v1/auth/**"| AUTH["Auth Service<br/>Spring Boot"]
    AUTH -->|"JPA"| DB[("MariaDB")]
    GW -. "Routes futures selon disponibilité" .-> OTHER["Autres microservices<br/>Gestion · Project · Chat · Meeting · Notification"]
    AUTH -. "JWT signé" .-> GW
~~~

### Responsabilités du Gateway

- **Routage** : associer un chemin HTTP à l'instance du microservice cible.
- **Sécurité transversale** : appliquer les filtres JWT si configurés et rejeter les requêtes non authentifiées.
- **CORS** : contrôler les origines autorisées du frontend.
- **Rate limiting** : limiter les requêtes abusives, éventuellement avec Redis.
- **Observabilité** : propager un correlation ID et journaliser les métadonnées utiles sans exposer les tokens.
- **Gestion réseau** : configurer timeouts et réponses d'erreur cohérentes.

Le Gateway ne remplace pas la sécurité de Auth Service : le service valide lui-même le JWT avec Spring Security et reste responsable des règles d'accès à ses ressources. Une requête peut donc traverser le Gateway puis être refusée par le service avec **401** (non authentifiée) ou **403** (non autorisée).

### Exemple de parcours Login

~~~mermaid
sequenceDiagram
    actor Client
    participant GW as API Gateway
    participant Auth as Auth Service
    participant DB as MariaDB
    Client->>GW: POST /api/v1/auth/login
    GW->>GW: Filtres transversaux / routage
    GW->>Auth: Transmettre la requête vers Auth
    Auth->>DB: Rechercher l'utilisateur
    DB-->>Auth: Utilisateur
    Auth->>Auth: Vérifier BCrypt et 2FA
    Auth-->>GW: LoginResponse + tokens ou challenge
    GW-->>Client: Réponse HTTP
~~~

### Exemple de table de routage

| Chemin public | Service cible | Fonction |
|---|---|---|
| /api/v1/auth/register, /login, /2fa/** | Auth Service | Register, login, 2FA (routes déclarées dans les Controllers) |
| /api/v1/users/** | Auth Service | Profils et utilisateurs |
| /api/v1/organizations/** | Gestion Service | Organisations et membres |
| /api/v1/projects/** | Project Service | Projets et Scrum |
| /api/v1/chat/** | Chat Service | Conversations et canaux |

Les routes des autres services sont des routes d'architecture cible : elles ne doivent être activées que lorsque les services correspondants sont disponibles et configurés. Les méthodes refresh/logout existent dans AuthService, mais leurs mappings HTTP ne sont pas encore déclarés dans AuthController ; les chemins correspondants ne sont donc pas disponibles via HTTP à ce stade.

## 8. Cycle de vie du Refresh Token

```mermaid
flowchart TD
    A["Connexion réussie"] --> B["Créer access token"]
    A --> C["Créer refresh token"]
    C --> D["Persister le refresh token"]
    D --> E["Access token expiré"]
    E --> F["Client présente le refresh token"]
    F --> G["Vérifier existence, expiration et révocation"]
    G --> H{"Token valide ?"}
    H -->|"Non"| I["Rejeter la demande"]
    H -->|"Oui"| J["Autoriser le renouvellement"]
    J --> K["Retourner les nouveaux tokens selon le flux implémenté"]
```

Les tests de `RefreshTokenService` couvrent notamment les tokens expirés, révoqués, inconnus, les utilisateurs bloqués, la validation et la révocation. Le comportement exact de rotation doit être confirmé dans l'implémentation du service.

## 9. API utilisateur

Base path : `/api/v1/users`

| Méthode | Route | Description | Accès |
|---|---|---|---|
| GET | `/me` | Profil de l'utilisateur connecté | Authentifié |
| GET | `/` | Liste des utilisateurs | ADMIN |
| POST | `/` | Créer un utilisateur | Authentifié selon la configuration actuelle |
| GET | `/{id}` | Consulter un profil | Propriétaire ou ADMIN |
| PUT | `/{id}` | Modifier son profil | Propriétaire |
| PATCH | `/{id}/role` | Modifier un rôle | ADMIN |
| DELETE | `/{id}` | Supprimer un utilisateur | ADMIN |

### Image de profil

Base path : `/api/v1/users/me/image`

| Méthode | Route | Description |
|---|---|---|
| POST | `/` | Téléverser ou remplacer l'image |
| GET | `/` | Obtenir les métadonnées de l'image |
| GET | `/file` | Récupérer le fichier image |
| DELETE | `/` | Supprimer l'image |

## 10. Stratégie de tests

Le projet utilise JUnit 5, Mockito et MockMvc.

```mermaid
flowchart TB
    subgraph Unit["Tests unitaires"]
        A["AuthServiceTest"]
        B["UserServiceTest"]
        C["RefreshTokenServiceTest"]
        M["Mockito<br/>Dépendances simulées"]
        A --> M
        B --> M
        C --> M
    end
    subgraph Web["Tests de contrôleur"]
        D["UserControllerTest"]
        E["MockMvc + JWT simulé"]
        D --> E
    end
    subgraph App["Application"]
        F["Controllers"]
        G["Services"]
        H["Repositories"]
        DB[("MariaDB")]
        F --> G --> H --> DB
    end
    E -. "Exécute les requêtes HTTP simulées" .-> F
    M -. "Isole les services" .-> G
```

### Tests unitaires des services

| Classe de test | Ce qui est vérifié |
|---|---|
| `AuthServiceTest` | Scénarios métier d'inscription et d'authentification |
| `UserServiceTest` | Création, recherche, liste et mise à jour des utilisateurs, erreurs métier |
| `RefreshTokenServiceTest` | Création, validation, expiration, révocation et utilisateur bloqué |

Mockito remplace les dépendances (repositories, encodeur, etc.) afin de tester la logique du service isolément.

### Tests des contrôleurs

`UserControllerTest` utilise MockMvc et un JWT simulé pour vérifier les réponses HTTP et les règles d'accès, par exemple :
- ADMIN peut consulter la liste des utilisateurs ;
- USER reçoit `403 Forbidden` pour cette route ;
- une requête sans authentification reçoit `401 Unauthorized` ;
- un utilisateur peut consulter son propre profil ;
- un utilisateur ne peut pas consulter le profil d'un autre utilisateur ;
- un ADMIN peut modifier le rôle d'un autre utilisateur ;
- un ADMIN ne peut pas modifier son propre rôle selon la règle métier testée.

### Exécuter les tests

Depuis le dossier `auth-service` :

```bash
./mvnw clean test
```

Ou, si Maven est installé :

```bash
mvn clean test
```

Les rapports Surefire sont générés dans `target/surefire-reports/`.

**Important :** les tests unitaires et MockMvc ne prouvent pas à eux seuls que l'application fonctionne avec une vraie base MariaDB. Des tests d'intégration (par exemple avec Testcontainers) sont recommandés pour valider les repositories, migrations/schéma et échanges entre composants.


## 11. Docker — construire et gérer Auth Service

Le fichier auth-service/docker-compose.yaml démarre deux conteneurs :

- **auth-service** : construit l'image Java à partir du Dockerfile et expose le port 8081 ;
- **mariadb** : utilise MariaDB 11.4, attend son healthcheck avant le démarrage de l'API et conserve les données dans le volume Docker mariadb_data.

> **Prérequis JWT non encore automatisé :** JwtConfig exige `classpath:keys/private.pem`, mais la clé privée n'est pas versionnée (à juste titre) et le Compose actuel ne la monte pas. Avant de démarrer dans un environnement propre, fournir la clé privée par un secret/fichier monté en lecture seule et adapter JwtConfig pour charger ce chemin externe. Sans cette étape, le contexte Spring peut échouer au démarrage.

### 1. Préparer la configuration

Depuis la racine du dépôt :

~~~bash
cd auth-service
cp .env.example .env
~~~

Modifier .env et renseigner des valeurs locales fortes pour DB_USERNAME, DB_PASSWORD et DB_ROOT_PASSWORD. Ne jamais committer le vrai fichier .env.

### 2. Construire et démarrer

~~~bash
docker compose up -d --build
~~~

### 3. Vérifier les conteneurs et les logs

~~~bash
docker compose ps
docker compose logs -f auth-service
docker compose logs -f mariadb
~~~

### 4. Redémarrer ou reconstruire

~~~bash
docker compose restart auth-service
docker compose up -d --build auth-service
~~~

### 5. Arrêter l'environnement

~~~bash
docker compose stop
~~~

Pour arrêter et supprimer les conteneurs/réseaux créés par Compose sans supprimer les données persistées :

~~~bash
docker compose down
~~~

> **Attention aux données :** docker compose down -v supprime aussi le volume mariadb_data et donc les données locales de la base. Ne l'utiliser que si la suppression complète de la base est volontaire.

### 6. Ports et dépannage

| Élément | Port hôte | Port conteneur |
|---|---:|---:|
| Auth Service | 8081 | 8081 |
| MariaDB | 3306 | 3306 |

Si le port **3306** est déjà utilisé par une MariaDB installée localement, arrêter ce service local ou modifier le mapping Compose en 3307:3306. Dans ce second cas, l'application dans Docker continue d'utiliser mariadb:3306 sur le réseau Compose ; seul l'accès depuis l'hôte utilise le port 3307.

Vérifier l'état de MariaDB avec docker compose ps et ses logs avant de diagnostiquer un échec de connexion de l'API.

## 12. Points de vigilance avant la production

- Ne jamais publier le fichier de clé privée JWT, les mots de passe ou les fichiers `.env`.
- Injecter les secrets via des variables d'environnement ou un gestionnaire de secrets.
- Vérifier le hashage et le cycle de rotation/révocation des refresh tokens.
- Ajouter des tests d'intégration avec une base de données isolée.
- Vérifier les limites de taille et le type réel des fichiers image téléversés.
- Revoir les niveaux de logs et la configuration JPA pour un profil production.
- Ajouter les mappings HTTP refresh/logout (les méthodes de service et DTO existent, mais les routes ne sont pas encore exposées).

## 13. Technologies

Java 21 · Spring Boot · Spring Security · Spring Data JPA · Hibernate · MariaDB · JWT/OAuth2 Resource Server · BCrypt · TOTP · JUnit 5 · Mockito · MockMvc · Maven
