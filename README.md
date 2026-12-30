# Gestion de Projet — Scrum

**Plateforme collaborative multi-entreprise de gestion de projets Scrum et de communication d'équipe.**

## Documentation
- [System Design & Architecture](docs/architecture/system-design.md)
- [Auth Service — Architecture, API, Gateway, Docker & Tests](docs/auth-service/README.md)
- [Revue technique Auth, MCD/MLD et UML](docs/reviews/auth-service-and-data-model-review.md)
- [UML — Revue et modèle de domaine](docs/uml/README.md)
- [MCD — Modèles conceptuels](docs/merice/mcd/README.md)
- [MLD — Modèles logiques](docs/merice/mld/README.md)
- [Cahier des charges](https://drive.google.com/file/d/1SP3YmWVShG3mvG9OU1dONClCHTFv7QXZ/view?usp=drive_link)

## Périmètre fonctionnel
Gestion des entreprises et espaces de travail, utilisateurs et permissions, projets, Product Backlog, Sprints, tâches, invitations, messagerie, canaux, appels audio/vidéo, partage d'écran et notifications.

## Architecture cible
Architecture microservices polyglotte : **Spring Boot / Java** et **Express.js / Node.js**, avec **Spring Cloud Gateway** comme API Gateway. Stack complémentaire cible : PostgreSQL, Redis, RabbitMQ, Socket.IO, WebRTC/LiveKit, MinIO, SMTP, Nginx, Docker Compose et GitHub Actions.

> **Architecture :** l'API Gateway est le point d'entrée HTTP de la plateforme et route les requêtes vers les microservices. Le dépôt versionne Auth Service ainsi que son Dockerfile et son Docker Compose pour MariaDB. Le Gateway est documenté comme point d'entrée architectural ; son code de déploiement n'est pas encore versionné ici. Les routes des autres microservices représentent les intégrations prévues et doivent être activées avec leurs services.

## Vue d'architecture

~~~mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
flowchart LR
  FE[React + TypeScript] --> GW[Spring Cloud Gateway]
  GW <--> REDIS[(Redis Cache)]
  GW --> AUTH[Auth Service - Spring Boot]
  GW --> GEST[Gestion Service - Spring Boot]
  GW --> PROJ[Project Service - Spring Boot]
  GW --> CHAT[Chat Service - Express.js]
  GW --> MEET[Meeting Service - Spring Boot ou Express.js]
  GW --> NOTIF[Notification Service - Spring Boot ou Express.js]
  AUTH --> DB1[(Auth DB)]
  GEST --> DB2[(Gestion DB)]
  PROJ --> DB3[(Project DB)]
  CHAT --> DB4[(Chat DB)]
  MEET --> DB5[(Meeting DB)]
  NOTIF --> DB6[(Notification DB)]
  AUTH -. events .-> MQ[RabbitMQ]
  GEST -. events .-> MQ
  PROJ -. events .-> MQ
  CHAT -. events .-> MQ
  MQ -. consume .-> NOTIF
~~~

## Stack technique

| Couche | Technologies |
|---|---|
| Frontend | React, TypeScript |
| API Gateway | Spring Cloud Gateway (Java, WebFlux) |
| Microservices Java | Spring Boot, Spring Security, Spring Data JPA / Hibernate |
| Microservices Node.js | Express.js |
| Base de données cible | PostgreSQL (services futurs) ; MariaDB (Auth actuel) |
| Cache | Redis |
| Message Broker | RabbitMQ |
| Chat temps réel | Socket.IO (côté Express.js si retenu pour Chat Service) |
| Audio / Vidéo | WebRTC, LiveKit |
| Stockage fichiers | MinIO |
| E-mails | SMTP (Spring Mail ou Nodemailer selon le service) |
| Reverse Proxy | Nginx |
| Conteneurisation | Docker, Docker Compose |
| CI | GitHub Actions |

## Principes
- Chaque microservice est propriétaire de ses données.
- Les appels synchrones passent par des API internes ; les événements asynchrones passent par RabbitMQ.
- Redis sert au cache/rate limiting ; PostgreSQL reste la source de vérité.
- Les réponses privées ne sont jamais mises en cache sans clé tenant/utilisateur et contrôle d'autorisation.
- Chaque service vérifie les permissions métier et l'isolation multi-tenant.

## Démarrage — Auth Service avec Docker

Depuis la racine du dépôt :

~~~bash
cd auth-service
cp .env.example .env
# Compléter les variables DB_USERNAME, DB_PASSWORD et DB_ROOT_PASSWORD dans .env
docker compose up -d --build
docker compose ps
docker compose logs -f auth-service
~~~

L'API est exposée sur le port 8081 et MariaDB sur le port 3306. Si 3306 est déjà utilisé sur la machine, modifier le port hôte dans auth-service/docker-compose.yaml (par exemple 3307:3306). L'application dans le réseau Docker continue à joindre MariaDB via mariadb:3306.

Pour arrêter sans supprimer les données :

~~~bash
docker compose down
~~~

La documentation détaillée des commandes, du dépannage et du rôle du Gateway est disponible dans [Auth Service — Architecture, API, Gateway, Docker & Tests](docs/auth-service/README.md).
