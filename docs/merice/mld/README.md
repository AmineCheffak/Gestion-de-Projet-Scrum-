# Data Model Design — MLD par microservice

> **Statut : modèle logique de référence, à distinguer selon l'implémentation.** Auth Service utilise actuellement MariaDB/JPA ; son MLD est aligné sur les Entities présentes. Les autres services et leurs modèles restent des conceptions cibles (PostgreSQL proposé). Aucune table Project n'est encore implémentée dans ce dépôt.

## 1. Objectifs et principes

Le modèle supporte une plateforme Scrum collaborative multi-entreprise : comptes, organisations, invitations, projets, Product Backlog, Sprints, tâches, messagerie, réunions et notifications.

- **Database per service :** chaque microservice possède ses tables, migrations et accès aux données.
- **Data ownership :** un service est seul responsable de l'écriture de ses données.
- **No cross-service foreign keys :** un UUID externe est une référence logique, jamais une FK SQL entre bases.
- **UUID :** identifiants stables pour les échanges REST et RabbitMQ.
- **UTC :** dates stockées en TIMESTAMPTZ UTC.
- **Security by design :** aucun mot de passe ou token brut persisté ; rôles et permissions vérifiés côté service.
- **Auditabilité :** les changements importants gardent un historique ou des dates métier.

## 2. Vue globale — ownership des données

~~~mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
flowchart TB
    GW[Spring Cloud Gateway]
    GW --> AUTH[Auth Service\nSpring Boot]
    GW --> ORG[Gestion Service\nSpring Boot]
    GW --> PROJ[Project Service\nSpring Boot]
    GW --> CHAT[Chat Service\nExpress.js + Socket.IO]
    GW --> MEET[Meeting Service\nTechnologie à confirmer]
    GW --> NOTIF[Notification Service\nTechnologie à confirmer]
    AUTH --> ADB[(Auth DB)]
    ORG --> ODB[(Gestion DB)]
    PROJ --> PDB[(Project DB)]
    CHAT --> CDB[(Chat DB)]
    MEET --> MDB[(Meeting DB)]
    NOTIF --> NDB[(Notification DB)]
    AUTH -. domain events .-> MQ[RabbitMQ]
    ORG -. domain events .-> MQ
    PROJ -. domain events .-> MQ
    CHAT -. domain events .-> MQ
    MQ -. consume .-> NOTIF
~~~

| Service | Stack cible | Propriétaire des données | MLD |
|---|---|---|---|
| Auth | Spring Boot + MariaDB (actuel) | Users, rôles, statut, 2FA, refresh tokens, images de profil | [auth.mmd](auth.mmd) |
| Gestion | Spring Boot | Organisations, adhésions, invitations | [gestion.mmd](gestion.mmd) |
| Project | Spring Boot | Projets, membres, backlog, sprints, tâches | [project.mmd](project.mmd) |
| Chat | Express.js + Socket.IO | Conversations, participants, canaux, messages, pièces jointes | [chat.mmd](chat.mmd) |
| Meeting | À confirmer | Réunions et participants | [meeting.mmd](meeting.mmd) |
| Notification | À confirmer | Notifications et préférences | [notification.mmd](notification.mmd) |

## 3. Conventions relationnelles

| Type PostgreSQL | Usage |
|---|---|
| UUID | PK et références interservices |
| VARCHAR(n) | noms, e-mails, statuts, valeurs courtes |
| TEXT | descriptions et contenu de message |
| BOOLEAN | indicateurs |
| DATE | dates métier sans heure |
| TIMESTAMPTZ | événements horodatés UTC |
| JSONB | payload d'événement ou métadonnées variables |
| BIGINT | taille de fichier en octets |

Conventions : tables/colonnes en snake_case ; chaque table possède une PK UUID ; FK locales uniquement ; timestamps created_at/updated_at selon le cycle de vie ; contraintes UNIQUE, NOT NULL, CHECK ; index sur les colonnes de filtre, jointure et tri. Les statuts sont contrôlés par ENUM PostgreSQL ou VARCHAR + CHECK et transitions validées côté métier.

## 4. Auth Service — Spring Boot + MariaDB (implémentation actuelle)

**Responsabilité constatée :** inscription, authentification, rôles globaux, état du compte, 2FA TOTP, refresh-token persistence et métadonnées d'images de profil.

| Table | Colonnes essentielles | Contraintes constatées dans JPA |
|---|---|---|
| users | id, first_name, last_name, email, password_hash, role, status, two_factor_enabled, two_factor_secret, created_at, updated_at | PK, email UNIQUE NOT NULL |
| refresh_tokens | id, token, expires_at, revoked, user_id, created_at | PK, token UNIQUE, FK locale user_id |
| user_images | id, user_id, url, created_at, updated_at | PK, user_id UNIQUE NOT NULL |

Le champ `refresh_tokens.token` contient le SHA-256 du token brut (pas le token brut). La révocation est représentée par un booléen `revoked`, pas par `revoked_at`. Le secret TOTP existe dans `users.two_factor_secret` ; le code actuel le stocke en clair, ce qui doit être corrigé par chiffrement au repos. L'image elle-même est stockée sur le filesystem ; `user_images.url` conserve le chemin relatif.

Relations : User 1 — 0..N RefreshTokens ; User 1 — 0..1 UserImage.

Le projet Auth utilise MariaDB dans application.yaml et docker-compose.yaml. Les autres services peuvent adopter PostgreSQL comme cible, mais cela ne décrit pas la base actuelle d'Auth.

Diagramme : [auth.mmd](auth.mmd).

## 5. Gestion Service — Spring Boot

**Responsabilité :** organisations/entreprises, adhésions, rôles d'organisation et invitations.

| Table | Colonnes essentielles | Contraintes |
|---|---|---|
| organizations | id, name, type, coordonnées, timestamps | PK |
| memberships | id, user_id, organization_id, role, status, joined_at | FK locale organization_id, UNIQUE(user_id, organization_id) |
| invitations | id, organization_id, invited_by_user_id, email, role, token_hash, status, expires_at, accepted_at | FK locale organization_id, token_hash UNIQUE |

user_id et invited_by_user_id sont des références vers Auth : aucune FK inter-base. L'invitation est vérifiée par token à usage unique ; son acceptation crée ou active une Membership.

Index recommandés : memberships(user_id), memberships(organization_id, status), invitations(organization_id, status), invitations(lower(email)), invitations(expires_at).

Règles : une adhésion active unique par utilisateur et organisation ; vérifier le rôle de l'invitant ; ne jamais accepter une invitation expirée, révoquée ou déjà consommée.

Diagramme : [gestion.mmd](gestion.mmd).

## 6. Project Service — Spring Boot

**Responsabilité :** projets Scrum, équipe projet, Product Backlog, Sprints, Sprint Backlog, tâches et historique.

| Table | Colonnes essentielles | Contraintes |
|---|---|---|
| projects | id, organization_id, name, description, status, dates, created_by_user_id | PK |
| project_members | id, project_id, user_id, project_role, joined_at, left_at | FK locale project_id ; unicité du membre actif par projet (index unique partiel si réadhésion historique permise) |
| sprints | id, project_id, name, goal, dates, status | FK locale project_id, end_date >= start_date |
| backlog_items | id, project_id, title, description, item_type, priority, status, product_backlog_order | FK locale project_id |
| sprint_backlog_items | id, sprint_id, backlog_item_id, position, added_at | FK locales Sprint/BacklogItem, UNIQUE(sprint_id, backlog_item_id) |
| tasks | id, project_id, backlog_item_id, sprint_id, title, status, priority, assigned_to_user_id, dates | FK locales Project/BacklogItem/Sprint |
| task_history | id, task_id, changed_by_user_id, old_status, new_status, change_note, changed_at | FK locale task_id |

organization_id, user_id, created_by_user_id, assigned_to_user_id et changed_by_user_id sont des références externes à Gestion/Auth. Elles sont validées via API interne ou événements.

Index recommandés : projects(organization_id, status), project_members(user_id), sprints(project_id, status), backlog_items(project_id, status, priority), tasks(project_id, status), tasks(assigned_to_user_id, status), task_history(task_id, changed_at DESC).

Règles : Sprint et BacklogItem associés au Sprint Backlog doivent appartenir au même projet ; une tâche assignée doit être membre actif du projet ; un sprint fermé ne reçoit plus de tâches actives sans action métier explicite. backlog_item_id et sprint_id sont facultatifs dans TASK ; si renseignés, ils doivent appartenir au même project_id que la tâche. Ajouter UNIQUE(sprint_id, backlog_item_id), et UNIQUE(sprint_id, position) si la position est unique. end_date doit être >= start_date pour Project et Sprint.

Diagramme : [project.mmd](project.mmd).

## 7. Chat Service — Express.js + Socket.IO

**Responsabilité :** conversations privées, participants, canaux de projet, messages et métadonnées des pièces jointes.

| Table | Colonnes essentielles | Contraintes |
|---|---|---|
| conversations | id, type, created_by_user_id, created_at | PK |
| conversation_participants | id, conversation_id, user_id, joined_at, left_at | FK locale conversation_id |
| channels | id, project_id, name, visibility, created_by_user_id | PK, UNIQUE(project_id, name) |
| messages | id, conversation_id NULL, channel_id NULL, sender_user_id, content, timestamps | FK locales, CHECK XOR |
| attachments | id, message_id, file_name, object_key, mime_type, size_bytes, uploaded_at | FK locale message_id |

user_id et project_id sont externes. Le fichier est stocké dans MinIO ; object_key conserve sa référence, pas le contenu binaire.

Index recommandés : messages(conversation_id, sent_at DESC), messages(channel_id, sent_at DESC), conversation_participants(user_id), channels(project_id, visibility), attachments(message_id).

Règles : un message appartient à une conversation OU à un canal, jamais aux deux. Prévoir une contrainte CHECK vérifiant exactement un parent non NULL. Vérifier l'accès avant lecture, envoi et diffusion Socket.IO. Limiter taille/type des fichiers et contrôler les permissions MinIO.

Diagramme : [chat.mmd](chat.mmd).

## 8. Meeting Service — technologie à confirmer

**Responsabilité :** planification des réunions Scrum, suivi des sessions et participants. LiveKit/WebRTC gère le transport audio/vidéo et le partage d'écran.

| Table | Colonnes essentielles | Contraintes |
|---|---|---|
| meetings | id, project_id, created_by_user_id, title, meeting_type, scheduled_at, started_at, ended_at, status, provider_room_id | PK |
| meeting_participants | id, meeting_id, user_id, status, joined_at, left_at | FK locale meeting_id, UNIQUE(meeting_id, user_id) |

project_id, created_by_user_id et user_id sont des références externes. Ne pas stocker les flux audio/vidéo dans PostgreSQL.

Index recommandés : meetings(project_id, scheduled_at), meetings(status, scheduled_at), meeting_participants(user_id).

Diagramme : [meeting.mmd](meeting.mmd).

## 9. Notification Service — technologie à confirmer

**Responsabilité :** notifications in-app, statut de lecture, préférences de livraison et consommation des événements RabbitMQ.

| Table | Colonnes essentielles | Contraintes |
|---|---|---|
| notifications | id, recipient_user_id, type, title, message, payload JSONB, source_event_id, is_read, read_at, created_at | PK |
| notification_preferences | id, user_id, email_enabled, in_app_enabled, updated_at | user_id UNIQUE |

recipient_user_id et user_id sont des références vers Auth. source_event_id sert à rendre la consommation RabbitMQ idempotente.

Index recommandés : notifications(recipient_user_id, created_at DESC), notifications(recipient_user_id, is_read, created_at DESC), notification_preferences(user_id).

Diagramme : [notification.mmd](notification.mmd).

## 10. Flux de données interservices

~~~mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
sequenceDiagram
    participant FE as React
    participant GW as Spring Cloud Gateway
    participant G as Gestion Service
    participant DB as Gestion DB
    participant MQ as RabbitMQ
    participant N as Notification Service
    participant SMTP as SMTP Provider
    FE->>GW: POST invitation
    GW->>G: Route + JWT
    G->>G: Vérifier rôle et tenant
    G->>DB: INSERT invitation
    DB-->>G: Commit
    G->>MQ: EmployeeInvited
    MQ-->>N: Consume event
    N->>SMTP: Envoyer e-mail
    SMTP-->>N: Delivery result
    G-->>GW: 201 Created
    GW-->>FE: Invitation créée
~~~

Publier l'événement après commit. Pour éviter la perte d'événements entre commit SQL et publication RabbitMQ, prévoir le pattern Transactional Outbox et des consommateurs idempotents.

## 11. Intégrité, sécurité et performance

- FK locales uniquement ; contraintes interservices validées par API ou événement.
- Indexer les colonnes de filtre, jointure locale et tri ; éviter les index redondants.
- Pagination des messages et notifications ; keyset pagination pour les historiques volumineux.
- Soft delete uniquement si audit/restauration le justifie ; définir une politique de rétention.
- Protéger les données privées par autorisation tenant + ressource, pas uniquement par UUID.
- Utiliser des transactions locales ; pas de transaction SQL distribuée entre services.
- Prévoir migrations versionnées : Flyway/Liquibase côté Spring et outil choisi côté Express, avec tests de migration.

## 12. Décisions à confirmer

1. Meeting et Notification seront-ils en Spring Boot ou Express.js ?
2. Company Admin est-il distinct de Scrum Master, Product Owner et Developer ?
3. Les statuts/types seront-ils des ENUM PostgreSQL ou des tables de référence ?
4. Les appels vidéo seront-ils intégrés à LiveKit ou à une autre solution ?
5. Quelles règles de rétention appliquer aux messages, pièces jointes et notifications ?
6. Payment reste hors V1 tant qu'un paiement transactionnel précis n'est pas validé.

## 13. État d'avancement

Ce document et les diagrammes Mermaid décrivent le design cible du MLD. Ils devront être alignés sur les migrations SQL/JPA/ORM réellement créées et sur les décisions validées par le Product Owner.
