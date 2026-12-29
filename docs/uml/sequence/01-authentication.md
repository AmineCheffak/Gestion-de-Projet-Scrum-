# Authentication — séquences

## 1. Inscription

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Visiteur
    participant FE as React App
    participant GW as Spring Cloud Gateway
    participant AUTH as Auth Service
    participant DB as Auth DB
    participant MQ as RabbitMQ
    participant NS as Notification Service
    participant SMTP as SMTP
    U->>FE: Remplit le formulaire
    FE->>GW: POST /auth/register
    GW->>AUTH: Transmet la requête (rate limit)
    AUTH->>AUTH: Valide les champs et normalise l'email
    AUTH->>DB: Recherche email existant
    alt Email déjà utilisé / données invalides
        DB-->>AUTH: Compte existant ou validation échouée
        AUTH-->>FE: 409 / 400 avec erreur
    else Données valides
        AUTH->>AUTH: Hash password (Argon2id/bcrypt)
        AUTH->>DB: INSERT user (status=PENDING ou ACTIVE selon règle)
        DB-->>AUTH: User créé
        AUTH-->>GW: 201 Created
        GW-->>FE: Confirmation inscription
        opt Vérification e-mail activée
            AUTH-->>MQ: UserRegistered (après commit)
            MQ-->>NS: Consomme UserRegistered
            NS->>SMTP: Envoie e-mail de vérification
        end
    end
```

## 2. Connexion et émission des tokens

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Spring Cloud Gateway
    participant AUTH as Auth Service
    participant DB as Auth DB
    U->>FE: Saisit email et mot de passe
    FE->>GW: POST /auth/login
    GW->>AUTH: Route login
    AUTH->>DB: SELECT user by email
    DB-->>AUTH: User + password_hash + status
    AUTH->>AUTH: Vérifie hash et état du compte
    alt Identifiants invalides / compte bloqué
        AUTH-->>FE: 401 / 403
    else Identifiants valides
        AUTH->>AUTH: Génère access JWT + refresh token
        AUTH->>DB: Stocke hash refresh token + expiration
        DB-->>AUTH: Commit
        AUTH-->>FE: 200 + tokens (cookie HttpOnly recommandé)
        FE-->>U: Ouvre session
    end
```

## 3. Refresh token

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    participant FE as React App
    participant GW as Gateway
    participant AUTH as Auth Service
    participant DB as Auth DB
    FE->>GW: POST /auth/refresh + refresh token
    GW->>AUTH: Route refresh
    AUTH->>AUTH: Hash token reçu
    AUTH->>DB: Recherche token hash
    DB-->>AUTH: Token record
    alt Absent / expiré / révoqué
        AUTH-->>FE: 401 Unauthorized
    else Valide
        AUTH->>AUTH: Révoque ancien token et génère nouveau couple
        AUTH->>DB: UPDATE ancien + INSERT nouveau hash
        AUTH-->>FE: Nouveau access + refresh token
    end
```

## 4. Déconnexion

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','actorBkg':'#161b22','actorBorder':'#8b949e','actorTextColor':'#e6edf3','signalColor':'#e6edf3','signalTextColor':'#e6edf3','labelBoxBkgColor':'#21262d','labelBoxBorderColor':'#8b949e','loopTextColor':'#e6edf3','noteBkgColor':'#21262d','noteTextColor':'#e6edf3','noteBorderColor':'#8b949e','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Gateway
    participant AUTH as Auth Service
    participant DB as Auth DB
    U->>FE: Clique Déconnexion
    FE->>GW: POST /auth/logout (authentifié)
    GW->>AUTH: Route logout
    AUTH->>DB: Révoque refresh token/session
    DB-->>AUTH: Commit
    AUTH-->>FE: 204 No Content
    FE->>FE: Supprime données de session locales
    FE-->>U: Retour à la page Login
```
