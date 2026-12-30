# Authentification — séquences alignées sur le code

> Ces scénarios reprennent les Controllers et Services présents dans `auth-service`. Les chemins complets incluent le préfixe `/api/v1`. Les opérations refresh/logout sont actuellement implémentées au niveau service, mais leurs mappings HTTP sont absents d'AuthController.

## 1. Inscription

~~~mermaid
sequenceDiagram
    autonumber
    actor U as Visiteur
    participant FE as Frontend
    participant GW as API Gateway
    participant AUTH as AuthController / AuthService
    participant DB as MariaDB
    U->>FE: Soumet les informations
    FE->>GW: POST /api/v1/auth/register
    GW->>AUTH: Route vers Auth Service
    AUTH->>AUTH: @Valid + normalisation email
    AUTH->>DB: existsByEmail(email)
    alt Email déjà utilisé / données invalides
        AUTH-->>GW: 400 ou 409
        GW-->>FE: Erreur
    else Email disponible
        AUTH->>AUTH: BCrypt encode(password)
        AUTH->>DB: INSERT users (role=USER, status=ACTIVE)
        DB-->>AUTH: User sauvegardé
        AUTH-->>GW: 201 + UserResponse
        GW-->>FE: Compte créé
    end
~~~

## 2. Login sans 2FA

~~~mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as Frontend
    participant GW as API Gateway
    participant AUTH as AuthController / AuthService
    participant SEC as AuthenticationManager
    participant DB as MariaDB
    participant JWT as JwtEncoder
    participant RT as RefreshTokenService
    U->>FE: Saisit email et mot de passe
    FE->>GW: POST /api/v1/auth/login
    GW->>AUTH: LoginRequest
    AUTH->>SEC: authenticate(email,password)
    SEC->>DB: Charger UserDetails par email
    DB-->>SEC: User + password_hash + status
    SEC-->>AUTH: Authentification réussie
    AUTH->>DB: findByEmail(email)
    DB-->>AUTH: User
    alt 2FA désactivé
        AUTH->>RT: createRefreshToken(userId)
        RT->>DB: INSERT refresh_tokens (SHA-256 hash)
        DB-->>RT: Sauvegarde
        RT-->>AUTH: Refresh token brut
        AUTH->>JWT: Générer access JWT (15 min)
        JWT-->>AUTH: Access token
        AUTH-->>GW: LoginResponse avec tokens
        GW-->>FE: 200 OK
    else 2FA activé
        AUTH->>JWT: Générer challenge JWT (5 min)
        JWT-->>AUTH: Challenge token
        AUTH-->>GW: requiresTwoFactor=true
        GW-->>FE: Challenge requis, aucun access token
    end
~~~

## 3. Vérification 2FA après login

~~~mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as Frontend
    participant GW as API Gateway
    participant AUTH as AuthController / AuthService
    participant JWT as JwtDecoder
    participant DB as MariaDB
    participant TOTP as CodeVerifier
    U->>FE: Saisit le code TOTP
    FE->>GW: POST /api/v1/auth/2fa/verify
    GW->>AUTH: challengeToken + code
    AUTH->>JWT: Vérifier signature et expiration
    JWT-->>AUTH: Claims challenge
    AUTH->>AUTH: Vérifier purpose, token_type et subject
    AUTH->>DB: Charger User
    DB-->>AUTH: User + statut + secret 2FA
    AUTH->>TOTP: Vérifier code à 6 chiffres
    alt Challenge ou code invalide
        AUTH-->>GW: 401
        GW-->>FE: Authentification refusée
    else Code valide
        AUTH->>DB: Créer refresh token hashé
        AUTH->>JWT: Créer access token
        AUTH-->>GW: LoginResponse avec tokens
        GW-->>FE: 200 OK
    end
~~~

## 4. Setup, activation et désactivation 2FA

~~~mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur connecté
    participant FE as Frontend
    participant GW as API Gateway
    participant C as TwoFactorController
    participant S as TwoFactorService
    participant DB as MariaDB
    participant T as TOTP Generator / Verifier
    U->>FE: Demande setup
    FE->>GW: POST /api/v1/auth/2fa/setup + JWT
    GW->>C: Route authentifiée
    C->>S: setup(userId)
    S->>T: Generate secret
    S->>DB: Enregistrer two_factor_secret
    S-->>C: secret + otpauth URL
    C-->>FE: QR provisioning data
    U->>FE: Saisit OTP de son application
    FE->>GW: POST /api/v1/auth/2fa/enable + JWT
    GW->>C: code
    C->>S: enable(userId, code)
    S->>T: Vérifier OTP
    alt OTP valide
        S->>DB: two_factor_enabled = true
        S-->>FE: Activé
    else OTP invalide
        S-->>FE: 400
    end
    opt Désactivation
        FE->>GW: POST /api/v1/auth/2fa/disable + JWT
        GW->>C: code
        C->>S: disable(userId, code)
        S->>T: Vérifier OTP
        S->>DB: two_factor_enabled=false, secret=null
    end
~~~

## 5. Refresh token et logout — implémentés au niveau Service, mapping HTTP manquant

~~~mermaid
sequenceDiagram
    participant FE as Frontend
    participant AUTH as AuthService
    participant RT as RefreshTokenService
    participant DB as MariaDB
    FE->>AUTH: Appel métier prévu avec refresh token
    Note over FE,AUTH: Pas de @PostMapping /refresh dans AuthController actuellement
    AUTH->>RT: validateRefreshToken(rawToken)
    RT->>DB: Chercher SHA-256(token)
    DB-->>RT: Token + user
    RT-->>AUTH: User si non expiré/non révoqué/actif
    AUTH->>RT: revokeRefreshToken(oldToken)
    AUTH->>RT: createRefreshToken(userId)
    AUTH->>DB: Stocker hash du nouveau token
    AUTH-->>FE: AuthTokenResponse (service method)
~~~

**À faire pour exposer ces opérations :** ajouter des mappings POST `/api/v1/auth/refresh` et POST `/api/v1/auth/logout` avec les DTO `RefreshTokenRequest` et `LogoutRequest`. Le diagramme ne prétend pas que ces HTTP endpoints existent déjà.
