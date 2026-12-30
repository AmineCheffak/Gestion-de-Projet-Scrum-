# Gestion de Projet — Scrum

**Plateforme collaborative multi-entreprise de gestion de projets Scrum et de communication d'équipe.**

## Documentation
- [System Design & Architecture](docs/architecture/system-design.md)
- [Auth Service — Architecture, API & Tests](docs/auth-service/README.md)
- [UML — Revue et modèle de domaine](docs/uml/README.md)
- [Data Model Design — MLD par microservice](docs/uml/mld/README.md)
- [Cahier des charges](https://drive.google.com/file/d/1SP3YmWVShG3mvG9OU1dONClCHTFv7QXZ/view?usp=drive_link)

## Périmètre fonctionnel
Gestion des entreprises et espaces de travail, utilisateurs et permissions, projets, Product Backlog, Sprints, tâches, invitations, messagerie, canaux, appels audio/vidéo, partage d'écran et notifications.

## Architecture cible
Architecture microservices polyglotte : **Spring Boot / Java** et **Express.js / Node.js**, avec **Spring Cloud Gateway** comme API Gateway. Stack complémentaire cible : PostgreSQL, Redis, RabbitMQ, Socket.IO, WebRTC/LiveKit, MinIO, SMTP, Nginx, Docker Compose et GitHub Actions.

> **État actuel du dépôt :** le code de `auth-service` et la documentation sont versionnés. Les autres composants décrits comme « architecture cible » restent des propositions tant que leur code et leur intégration ne sont pas présents et vérifiés.

## Vue d'architecture

~~~mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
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
| Base de données | PostgreSQL |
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

## Démarrage
Le dépôt ne contient pas encore les applications Spring Boot/Express.js/React ni leur configuration Docker. Les commandes d'installation et de lancement seront ajoutées avec les projets et leurs fichiers de configuration.
