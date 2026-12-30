# System Design — Plateforme collaborative Scrum

> **Statut : architecture de la plateforme.** Auth Service est versionné avec son Dockerfile et son Docker Compose (Auth Service + MariaDB). Le Gateway est le point d'entrée décrit dans cette architecture ; les autres microservices et leurs routes sont à intégrer et valider au fur et à mesure de leur disponibilité.

## 1. Objectifs
Plateforme collaborative multi-entreprise pour gérer les espaces de travail, utilisateurs, rôles, projets Scrum, équipes, tâches et communication. Les priorités sont l'isolation des données par entreprise, la sécurité, la communication temps réel, la résilience et l'évolutivité.

## 2. Stack cible

| Domaine | Technologie | Responsabilité |
|---|---|---|
| Frontend | React + TypeScript | Interface |
| API Gateway | Spring Cloud Gateway (Java / WebFlux) | Routage, filtres, CORS et politiques transversales |
| Microservices Java | Spring Boot | Services métier Java |
| Microservices Node.js | Express.js | Services métier Node.js |
| Données | PostgreSQL | Persistance relationnelle |
| ORM Java | Spring Data JPA / Hibernate | Accès aux données des services Java |
| ORM Node.js | À choisir par service (Prisma ou Sequelize, par exemple) | Accès aux données des services Express |
| Cache | Redis | Cache de lecture, rate limiting, données temporaires |
| Messaging | RabbitMQ | Événements asynchrones |
| Temps réel | Socket.IO | Messages et notifications |
| Audio/vidéo | WebRTC + LiveKit | Réunions et partage d'écran |
| Fichiers | MinIO | Stockage objet |
| E-mails | SMTP via Spring Mail ou Nodemailer | Invitations et notifications |
| Reverse proxy | Nginx | TLS et entrée réseau |
| Conteneurs | Docker Compose | Environnement local |
| CI | GitHub Actions | Validation, tests et build |

**Répartition indicative à confirmer :** Auth, Gestion et Project peuvent être développés avec Spring Boot ; Chat peut être développé avec Express.js et Socket.IO. Le langage des services Meeting et Notification reste à décider selon les besoins et le code retenu. Il ne faut pas créer deux implémentations du même service.

## 3. Architecture globale

~~~mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
flowchart TB
    U[React + TypeScript] --> N[Nginx / TLS]
    N --> G[Spring Cloud Gateway]
    G <--> R[(Redis)]
    G --> A[Auth Service - Spring Boot]
    G --> O[Gestion Service - Spring Boot]
    G --> P[Project Service - Spring Boot]
    G --> C[Chat Service - Express.js]
    G --> M[Meeting Service - technologie à confirmer]
    G --> NO[Notification Service - technologie à confirmer]
    A --> ADB[(Auth DB)]
    O --> ODB[(Gestion DB)]
    P --> PDB[(Project DB)]
    C --> CDB[(Chat DB)]
    M --> MDB[(Meeting DB)]
    NO --> NDB[(Notification DB)]
    A -. events .-> Q[RabbitMQ]
    O -. events .-> Q
    P -. events .-> Q
    C -. events .-> Q
    Q -. consume .-> NO
    C --> S[Socket.IO]
    M --> L[LiveKit / WebRTC]
    O --> E[SMTP]
    P --> F[MinIO]
~~~

**Propriété des données :** chaque microservice est propriétaire de ses données. Aucun service ne lit directement la base d'un autre service. Les échanges passent par une API interne ou par RabbitMQ.

## 4. Découpage des services

### Auth Service — Spring Boot (proposition)
Inscription, connexion, hashage des mots de passe, access/refresh tokens, révocation et identité utilisateur. Les mots de passe sont hachés avec Argon2id ou bcrypt. Les rôles propres à une entreprise ou à un projet ne doivent pas être codés comme un rôle global unique sur User.

### Gestion / Organization Service — Spring Boot (proposition)
Entreprises et espaces de travail, adhésions, rôles et permissions au niveau entreprise, invitations, acceptation/refus/expiration et isolation tenant.

### Project Service — Spring Boot (proposition)
Projets, membres de projet, Product Backlog, Sprints, Sprint Backlog, tâches, affectations, priorités, statuts et historique métier.

### Chat Service — Express.js (proposition)
Conversations privées, canaux, messages, pièces jointes, accusés de lecture et Socket.IO. Vérifier l'accès à chaque conversation/canal avant toute lecture ou émission.

### Meeting Service — à confirmer
Réunions Scrum, sessions audio/vidéo, participants et partage d'écran via LiveKit/WebRTC.

### Notification Service — à confirmer
Notifications applicatives, consommation des événements RabbitMQ, e-mails SMTP et préférences utilisateur.

## 5. API Gateway — Spring Cloud Gateway

Le Gateway est le point d'entrée du frontend. Il ne porte pas la logique métier des entreprises, projets ou conversations.

Responsabilités :
- routage vers le service cible ;
- filtres d'authentification JWT (validation technique) ; autorisation métier revalidée par le service ;
- CORS, rate limiting, correlation ID et journalisation ;
- timeouts et gestion cohérente des erreurs ;
- cache uniquement pour les lectures explicitement éligibles, via Redis et un filtre/une couche de cache configurée ;
- aucune exposition directe des bases de données ou du broker au frontend.

Spring Cloud Gateway est réactif (WebFlux). Éviter d'y ajouter des dépendances bloquantes ou une pile Spring MVC. Les appels aux services doivent être configurés avec des timeouts et une gestion d'erreurs explicites.

### Routes proposées

| Méthode / chemin | Service cible | Accès |
|---|---|---|
| POST /api/v1/auth/register | Auth | Public, rate limited |
| POST /api/v1/auth/login | Auth | Public, rate limited |
| POST /api/v1/auth/refresh | Auth | Refresh token |
| POST /api/v1/auth/logout | Auth | Authentifié |
| /api/v1/organizations/** | Gestion | Auth + rôle/tenant |
| /api/v1/invitations/** | Gestion | Auth ou token d'invitation |
| /api/v1/projects/** | Project | Auth + appartenance projet |
| /api/v1/sprints/** | Project | Auth + permission projet |
| /api/v1/tasks/** | Project | Auth + permission projet |
| /api/v1/chat/** | Chat | Auth + accès conversation/canal |
| /api/v1/meetings/** | Meeting | Auth + accès réunion |
| /api/v1/notifications/** | Notification | Authentifié |
| /socket.io/** | Chat / temps réel | Authentification handshake ; config proxy WebSocket |

Les chemins seront alignés sur les contrôleurs réellement développés.

## 6. Stratégie Redis Caching

Redis est une optimisation ; PostgreSQL reste la source de vérité.

### Données candidates
- référentiels non sensibles et configuration publique ;
- résumé de projet après vérification des droits ;
- listes de statuts/priorités ;
- dashboards avec TTL court ;
- résultats de recherche non sensibles avec isolation tenant garantie.

### À ne pas mettre en cache par défaut
- login, register, refresh et logout ;
- secrets, tokens et réponses d'authentification ;
- données personnelles ou privées sans clé isolée par tenant/utilisateur ;
- messages privés, conversations et permissions sensibles ;
- réponses POST/PUT/PATCH/DELETE.

### Clés de cache
Exemples :
- pff:tenant:{tenantId}:project:{projectId}:summary:v1
- pff:tenant:{tenantId}:projects:list:{userId}:{filterHash}:v1
- pff:ratelimit:{route}:{subjectId}

Ne jamais utiliser projectId seul si le résultat dépend du tenant ou de l'utilisateur. L'autorisation doit être vérifiée avant de servir une donnée privée depuis Redis.

### TTL initiaux indicatifs

| Donnée | TTL initial |
|---|---:|
| Référentiels non sensibles | 15–60 min |
| Résumé projet | 30–120 s |
| Dashboard | 15–60 s |
| Rate limit | Fenêtre définie par route |
| Invitation | Pas de cache partagé ; expiration gérée en base |

### Invalidation
- modification projet : invalider les clés de ce projet ;
- changement de rôle/adhésion : invalider les caches de permissions et listes concernées ;
- modification tâche : invalider tâche, backlog et vues dashboard concernées ;
- invalider après commit réussi, jamais avant ;
- préférer l'invalidation ciblée par événement à FLUSHALL ;
- versionner les clés (v1) lors des changements de format.

Stratégie recommandée : cache-aside, TTL borné, invalidation après écriture réussie. Mesurer le hit ratio et la latence avant d'ajuster les TTL. Le cache ne doit pas contourner les contrôles d'autorisation.

## 7. Communication inter-services

### Synchrone — HTTP interne
Pour les réponses immédiates, par exemple vérifier l'existence d'un utilisateur. Prévoir timeouts, retries bornés uniquement pour opérations idempotentes, circuit breaker et propagation du correlation ID. Les services Java peuvent appeler des services Express via HTTP/JSON et inversement.

### Asynchrone — RabbitMQ
Pour diffuser des faits métier sans bloquer la requête principale.

Événements proposés : UserRegistered, EmployeeInvited, InvitationAccepted, OrganizationMemberAdded, ProjectCreated, TaskStatusChanged, MessageCreated et MeetingScheduled.

Prévoir eventId, version de schéma, idempotence des consommateurs, retry, dead-letter queue et transactional outbox.

### Exemple : invitation employé
1. Company Admin appelle Gestion via Gateway.
2. Gestion vérifie rôle et tenant.
3. Gestion stocke l'invitation avec token aléatoire haché et date d'expiration.
4. Après commit, Gestion publie EmployeeInvited.
5. Notification consomme l'événement et envoie l'e-mail.
6. L'employé accepte/refuse avec un token limité ; Gestion vérifie expiration et usage unique.
7. En cas d'acceptation, Gestion crée la Membership et publie InvitationAccepted.

## 8. Sécurité
- TLS en transit et secrets hors Git ;
- mots de passe hachés, jamais en clair ;
- access token court et refresh token rotatif/révocable ;
- chaque microservice vérifie les permissions métier ;
- contrôle tenant côté serveur à chaque requête ;
- ne jamais faire confiance à un tenantId envoyé par le client sans vérifier l'appartenance ;
- CORS restrictif, rate limiting et validation DTO ;
- logs sans mots de passe, tokens, contenu privé ou données sensibles ;
- moindre privilège pour PostgreSQL, Redis, RabbitMQ et MinIO.

## 9. Résilience et observabilité
Health checks liveness/readiness, timeouts explicites, retries bornés, circuit breaker, logs structurés avec traceId/correlationId, métriques de latence/taux d'erreur/cache hit ratio/profondeur de queue et traces distribuées. Prévoir sauvegardes PostgreSQL et tests de restauration.

## 10. Déploiement et gestion Docker

### Environnement disponible pour Auth Service

Le fichier auth-service/docker-compose.yaml lance actuellement Auth Service et MariaDB. Depuis le dossier auth-service :

~~~bash
cp .env.example .env
# Compléter les identifiants DB dans .env
docker compose up -d --build
docker compose ps
docker compose logs -f
docker compose restart auth-service
docker compose down
~~~

Le mapping par défaut publie Auth Service sur 8081 et MariaDB sur 3306. Si MariaDB locale utilise déjà 3306, modifier uniquement le port hôte, par exemple 3307:3306 ; le nom DNS interne reste mariadb:3306. Le volume mariadb_data conserve les données entre les arrêts.

Ne pas utiliser docker compose down -v sauf si la suppression du volume et des données de développement est intentionnelle.

### Architecture de déploiement cible

À terme, Docker Compose pourra orchestrer Gateway, les microservices, PostgreSQL, Redis, RabbitMQ et MinIO sur des réseaux privés. Cette orchestration globale n'est pas le fichier Compose actuellement versionné. En production, exposer uniquement Nginx/Gateway ; garder bases et brokers sur réseau privé. Ne jamais publier Redis, RabbitMQ ou PostgreSQL sur Internet.

## 11. Décisions à valider
- répartition finale Spring Boot / Express.js par microservice ;
- nombre final de services et propriétaire de chaque donnée ;
- base séparée par service ou instance PostgreSQL partagée avec bases logiques isolées ;
- stratégie JWT et clés de signature ;
- routes et versionnement API ;
- TTL/cache policy validés par mesure ;
- contrats RabbitMQ ;
- stratégie WebSocket derrière Gateway/Nginx ;
- déploiement et observabilité.

## 12. Modèle de données par service

Les MLD PostgreSQL proposés sont versionnés dans [docs/uml/mld](../uml/mld/README.md). Les tables sont séparées par propriétaire de données : Auth (identité), Gestion (organisations/adhésions/invitations), Project (projets/Scrum), Chat (conversations/canaux/messages), Meeting et Notification. Aucun FK ne traverse une frontière de microservice. Les UUID externes sont validés via API interne ou événements.

Le modèle V1 ne comprend pas Payment : le cahier des charges exclut les abonnements et offres commerciales (§1.8, page 5). Les services Meeting et Notification gardent une technologie à confirmer ; la répartition Spring Boot/Express.js n'est pas considérée comme une décision finale pour ces deux services.

## 13. État d'avancement
Ce document décrit l'architecture cible. Les services, routes, TTL, événements et composants ne seront marqués comme réalisés qu'après implémentation et tests.
