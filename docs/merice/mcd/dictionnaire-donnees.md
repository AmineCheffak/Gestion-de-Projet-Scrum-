# MCD global et dictionnaire de données — PFF

> **Statut : conception cible, non implémentée.** Ce modèle rassemble les données fonctionnelles de la plateforme. Il est construit à partir du cahier des charges PFF et des MLD par microservice déjà présents dans le dépôt. Il ne constitue pas une preuve de tables SQL déployées.

## 1. Périmètre fonctionnel couvert

- Comptes personnels et organisations (école, entreprise, grande entreprise).
- Adhésions, rôles d'organisation et invitations.
- Projets, membres, Product Backlog, Sprints, Sprint Backlog, tâches et historique.
- Conversations privées, participants, canaux et messages.
- Réunions Scrum, appels audio/vidéo et participants.
- Notifications et préférences de notification.

**Hors modèle V1 :** abonnements et offres commerciales (Payment), exclus du périmètre actuel du cahier des charges. Les métadonnées des pièces jointes sont incluses dans Chat ; les fichiers eux-mêmes sont stockés dans MinIO, pas dans PostgreSQL.

## 2. MCD global

Source Mermaid : [mcd-global.mmd](mcd-global.mmd).

Le MCD décrit les entités et associations métier. Les clés étrangères techniques et les types PostgreSQL sont détaillés dans les MLD de chaque microservice.

## 3. Dictionnaire de données

### 3.1 Auth Service (aligné sur le code actuel)

#### USER
| Attribut | Description | Règle constatée |
|---|---|---|
| id | Identifiant du compte | UUID, PK |
| first_name / last_name | Prénom et nom | Champs du profil |
| email | Adresse e-mail | Obligatoire, unique |
| password_hash | Empreinte du mot de passe | BCrypt dans le code |
| role | Rôle global | USER, ADMIN, COMPANY_ADMIN |
| status | État du compte | ACTIVE, INACTIVE, BLOCKED, PENDING_VERIFICATION |
| two_factor_enabled | 2FA activée | Booléen |
| two_factor_secret | Secret TOTP | Présent dans l'entité ; actuellement stocké en clair, à chiffrer |
| created_at / updated_at | Dates d'audit | Instant |

#### REFRESH_TOKEN
| Attribut | Description | Règle constatée |
|---|---|---|
| id | Identifiant du token | UUID, PK |
| user_id | Compte propriétaire | FK locale vers USER |
| token | Empreinte du refresh token | SHA-256 encodé Base64, unique ; token brut non persisté |
| expires_at | Expiration | Obligatoire |
| revoked | Révocation | Booléen, pas revoked_at |
| created_at | Date de création | Instant |

#### USER_IMAGE
| Attribut | Description | Règle constatée |
|---|---|---|
| id | Identifiant image | UUID, PK |
| user_id | Compte propriétaire | FK locale, unique (OneToOne) |
| url | Chemin relatif du fichier | Obligatoire ; fichier stocké sur disque, pas en DB |
| created_at / updated_at | Dates d'audit | LocalDateTime dans l'entité |

Relations : USER 1 — 0..N REFRESH_TOKEN ; USER 1 — 0..1 USER_IMAGE.

**Note d'implémentation :** Auth utilise MariaDB dans application.yaml et Docker Compose. Le MCD/MLD Auth décrit les Entities JPA réellement présentes ; les clés RSA sont des secrets runtime et ne sont pas des entités métier.

### 3.2 Gestion Service

#### ORGANIZATION
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de l'organisation | Identifiant unique |
| name | Nom de l'organisation | Obligatoire |
| type | Type : SCHOOL, COMPANY, LARGE_COMPANY | Valeur contrôlée |
| address | Adresse | Facultatif |
| contact_email | E-mail de contact | Facultatif, format valide si renseigné |
| phone | Téléphone | Facultatif |
| created_at | Date de création | Horodatage UTC |
| updated_at | Dernière modification | Horodatage UTC |

#### MEMBERSHIP
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de l'adhésion | Identifiant unique |
| user_id | Utilisateur membre | Référence externe Auth |
| organization_id | Organisation | Référence locale ORGANIZATION |
| role | Rôle dans cette organisation | Company Admin ou rôle autorisé, valeurs à valider |
| status | État de l'adhésion | ACTIVE, REMOVED, SUSPENDED selon politique |
| joined_at | Date d'adhésion | Facultatif avant activation |
| ended_at | Date de fin d'accès | NULL tant que l'adhésion est active |

Contrainte métier : un utilisateur peut appartenir à plusieurs organisations ; une seule adhésion active par couple utilisateur/organisation. Le compte personnel et l'historique sont conservés après retrait d'une organisation.

#### INVITATION
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de l'invitation | Identifiant unique |
| organization_id | Organisation invitante | Référence locale ORGANIZATION |
| invited_by_user_id | Auteur de l'invitation | Référence externe Auth |
| email | E-mail invité | Obligatoire |
| role | Rôle proposé | Valeur autorisée dans l'organisation |
| token_hash | Empreinte du jeton | Unique, usage unique |
| status | État | PENDING, ACCEPTED, REFUSED, EXPIRED, REVOKED |
| expires_at | Date d'expiration | Obligatoire |
| accepted_at | Date d'acceptation | NULL sauf acceptation |
| created_at | Date de création | Horodatage UTC |

### 3.3 Project Service

#### PROJECT
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant du projet | Identifiant unique |
| organization_id | Organisation propriétaire | Référence externe Gestion |
| name | Nom du projet | Obligatoire |
| description | Description | Facultatif |
| status | État du projet | Valeur contrôlée |
| start_date | Début prévu | Facultatif |
| end_date | Fin prévue | Facultatif, >= start_date |
| created_by_user_id | Créateur | Référence externe Auth |
| created_at / updated_at | Dates d'audit | Horodatage UTC |

Règle : un projet appartient à une seule organisation. Seul un Product Owner ou un Scrum Master peut créer un projet selon le cahier des charges.

#### PROJECT_MEMBER
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de participation | Identifiant unique |
| project_id | Projet | Référence locale PROJECT |
| user_id | Utilisateur | Référence externe Auth |
| project_role | Rôle dans le projet | Product Owner, Scrum Master, Developer, selon attribution |
| joined_at | Date d'ajout | Horodatage |
| left_at | Date de départ | NULL si membre actif |

Contrainte : unicité du couple (project_id, user_id) pour une participation active.

#### BACKLOG_ITEM
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de l'élément | Identifiant unique |
| project_id | Projet propriétaire | Référence locale PROJECT |
| title | Titre | Obligatoire |
| description | Description | Facultatif |
| item_type | Type d'élément | Valeur contrôlée (ex. User Story, Bug) |
| priority | Priorité | Valeur contrôlée |
| status | État | Valeur contrôlée |
| product_backlog_order | Position dans le Product Backlog | Entier, ordre unique par projet si requis |
| created_at / updated_at | Dates d'audit | Horodatage UTC |

#### SPRINT
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant du Sprint | Identifiant unique |
| project_id | Projet | Référence locale PROJECT |
| name | Nom | Obligatoire |
| goal | Sprint Goal | Obligatoire selon règle métier |
| start_date | Date de début | Obligatoire |
| end_date | Date de fin | Obligatoire, >= start_date |
| status | État du Sprint | PLANNED, ACTIVE, COMPLETED, CANCELLED selon workflow |

#### SPRINT_BACKLOG_ITEM
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de l'association | Identifiant unique |
| sprint_id | Sprint | Référence locale SPRINT |
| backlog_item_id | Élément de backlog | Référence locale BACKLOG_ITEM |
| position | Ordre dans le Sprint Backlog | Entier |
| added_at | Date d'ajout | Horodatage |

Contrainte : un même élément ne doit pas être ajouté deux fois au même Sprint. Sprint et BacklogItem doivent appartenir au même projet.

#### TASK
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de la tâche | Identifiant unique |
| project_id | Projet | Référence locale PROJECT |
| backlog_item_id | Élément parent | Référence locale BACKLOG_ITEM, facultative |
| sprint_id | Sprint | Référence locale SPRINT, facultative |
| title | Titre | Obligatoire |
| description | Description | Facultatif |
| status | Statut | TO_DO, IN_PROGRESS, DONE selon cahier des charges |
| priority | Priorité | Valeur contrôlée |
| assigned_to_user_id | Responsable | Référence externe Auth, facultative |
| created_by_user_id | Créateur | Référence externe Auth |
| due_date | Échéance | Facultative |
| created_at / updated_at | Dates d'audit | Horodatage UTC |

Règles : le responsable doit être membre du projet ; le backlog item et le sprint, s'ils sont renseignés, doivent appartenir au même projet que la tâche.

#### TASK_HISTORY
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de l'événement | Identifiant unique |
| task_id | Tâche concernée | Référence locale TASK |
| changed_by_user_id | Auteur du changement | Référence externe Auth |
| old_status | Ancien statut | Facultatif lors de la création |
| new_status | Nouveau statut | Valeur contrôlée |
| change_note | Commentaire | Facultatif |
| changed_at | Date du changement | Horodatage UTC |

### 3.4 Chat Service

#### CONVERSATION
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de conversation | Identifiant unique |
| type | Type de conversation | PRIVATE ou GROUP si groupe privé autorisé |
| created_by_user_id | Créateur | Référence externe Auth |
| created_at | Date de création | Horodatage UTC |

#### CONVERSATION_PARTICIPANT
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de participation | Identifiant unique |
| conversation_id | Conversation | Référence locale CONVERSATION |
| user_id | Participant | Référence externe Auth |
| joined_at | Date d'entrée | Horodatage |
| left_at | Date de sortie | NULL si actif |

#### CHANNEL
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant du canal | Identifiant unique |
| project_id | Projet associé | Référence externe Project |
| name | Nom du canal | Obligatoire, unique par projet |
| visibility | Visibilité | PUBLIC ou PRIVATE |
| created_by_user_id | Créateur | Référence externe Auth |
| created_at | Date de création | Horodatage UTC |

#### MESSAGE
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant du message | Identifiant unique |
| conversation_id | Conversation privée | Référence locale, nullable |
| channel_id | Canal | Référence locale, nullable |
| sender_user_id | Expéditeur | Référence externe Auth |
| content | Contenu | Obligatoire |
| sent_at | Date d'envoi | Horodatage UTC |
| edited_at | Date de modification | Facultatif |
| deleted_at | Date de suppression logique | Facultatif |

Contrainte essentielle : un message appartient à une conversation OU à un canal, jamais aux deux. Vérifier les droits avant lecture, envoi et diffusion temps réel.

#### ATTACHMENT
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de la pièce jointe | Identifiant unique |
| message_id | Message parent | Référence locale MESSAGE |
| file_name | Nom du fichier | Obligatoire |
| object_key | Clé de stockage MinIO | Obligatoire, unique |
| mime_type | Type MIME | Valeur autorisée selon politique |
| size_bytes | Taille en octets | Positive et limitée |
| uploaded_at | Date d'envoi | Horodatage UTC |

Le contenu binaire est conservé dans MinIO ; PostgreSQL conserve uniquement les métadonnées et la clé objet.

### 3.5 Meeting Service

#### MEETING
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de réunion | Identifiant unique |
| project_id | Projet | Référence externe Project |
| created_by_user_id | Organisateur | Référence externe Auth |
| title | Titre | Obligatoire |
| meeting_type | Type | Sprint Planning, Daily, Review, Retrospective ou autre réunion |
| scheduled_at | Date planifiée | Obligatoire |
| started_at / ended_at | Début et fin réels | Facultatifs |
| status | État | SCHEDULED, LIVE, COMPLETED, CANCELLED |
| provider_room_id | Identifiant de room LiveKit/WebRTC | Facultatif |

#### MEETING_PARTICIPANT
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant de participation | Identifiant unique |
| meeting_id | Réunion | Référence locale MEETING |
| user_id | Participant | Référence externe Auth |
| status | État de participation | INVITED, JOINED, LEFT, DECLINED |
| joined_at / left_at | Horodatage de présence | Facultatif |

### 3.6 Notification Service

#### NOTIFICATION
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant | Identifiant unique |
| recipient_user_id | Destinataire | Référence externe Auth |
| type | Type de notification | Valeur contrôlée |
| title | Titre | Obligatoire |
| message | Contenu | Obligatoire |
| payload | Données complémentaires | JSON |
| source_event_id | Événement source | Idempotence de consommation |
| is_read | Lu ou non | Défaut false |
| read_at | Date de lecture | NULL si non lu |
| created_at | Date de création | Horodatage UTC |

#### NOTIFICATION_PREFERENCE
| Attribut | Description | Règle |
|---|---|---|
| id | Identifiant | Identifiant unique |
| user_id | Utilisateur | Référence externe Auth, unique |
| email_enabled | E-mail activé | Défaut true, à confirmer |
| in_app_enabled | Notification in-app activée | Défaut true, à confirmer |
| updated_at | Date de modification | Horodatage UTC |

## 4. Associations et cardinalités

| Association | Cardinalité | Interprétation |
|---|---|---|
| USER — MEMBERSHIP — ORGANIZATION | USER 0..N, ORGANIZATION 0..N | Un utilisateur peut appartenir à plusieurs organisations ; une organisation a plusieurs membres |
| ORGANIZATION — INVITATION | 1 — 0..N | Une organisation émet plusieurs invitations |
| USER — INVITATION | 1 — 0..N | Un utilisateur autorisé peut émettre plusieurs invitations |
| ORGANIZATION — PROJECT | 1 — 0..N | Une organisation possède plusieurs projets ; un projet appartient à une organisation |
| PROJECT — PROJECT_MEMBER — USER | N — N | Un projet regroupe plusieurs utilisateurs |
| PROJECT — BACKLOG_ITEM | 1 — 0..N | Un Product Backlog appartient à un projet |
| PROJECT — SPRINT | 1 — 0..N | Un projet comporte plusieurs Sprints |
| SPRINT — SPRINT_BACKLOG_ITEM — BACKLOG_ITEM | N — N | Des éléments du Product Backlog sont sélectionnés dans un Sprint |
| PROJECT — TASK | 1 — 0..N | Une tâche appartient à un projet |
| TASK — TASK_HISTORY | 1 — 0..N | Une tâche conserve ses changements |
| CONVERSATION — CONVERSATION_PARTICIPANT — USER | N — N | Une conversation privée a plusieurs participants |
| PROJECT — CHANNEL | 1 — 0..N | Un projet peut proposer plusieurs canaux |
| CONVERSATION / CHANNEL — MESSAGE | 1 — 0..N | Un message appartient à un seul parent |
| PROJECT — MEETING | 1 — 0..N | Un projet planifie des réunions |
| MEETING — MEETING_PARTICIPANT — USER | N — N | Une réunion comporte plusieurs participants |
| USER — NOTIFICATION | 1 — 0..N | Un utilisateur reçoit plusieurs notifications |
| USER — NOTIFICATION_PREFERENCE | 1 — 0..1 | Un utilisateur a au plus un jeu de préférences |

## 5. Répartition par microservice

| Microservice | Entités possédées | Base de données |
|---|---|---|
| Auth | USER, REFRESH_TOKEN | Auth DB |
| Gestion | ORGANIZATION, MEMBERSHIP, INVITATION | Gestion DB |
| Project | PROJECT, PROJECT_MEMBER, BACKLOG_ITEM, SPRINT, SPRINT_BACKLOG_ITEM, TASK, TASK_HISTORY | Project DB |
| Chat | CONVERSATION, CONVERSATION_PARTICIPANT, CHANNEL, MESSAGE, ATTACHMENT | Chat DB |
| Meeting | MEETING, MEETING_PARTICIPANT | Meeting DB |
| Notification | NOTIFICATION, NOTIFICATION_PREFERENCE | Notification DB |

## 6. Règles d'architecture des données

1. Chaque microservice est seul propriétaire de ses tables et de ses écritures.
2. Aucune clé étrangère SQL ne traverse une base de microservice.
3. Les identifiants d'autres services sont des UUID de référence externe, validés par API interne ou événements.
4. Les permissions sont vérifiées côté serveur pour chaque ressource et chaque tenant.
5. Les dates techniques sont stockées en UTC (TIMESTAMPTZ dans PostgreSQL).
6. Les mots de passe et refresh tokens sont stockés sous forme de hash.
7. Les événements RabbitMQ doivent être consommés de manière idempotente ; utiliser un Transactional Outbox pour fiabiliser la publication.
8. Les appels audio/vidéo et le partage d'écran utilisent un fournisseur temps réel ; les flux médias ne sont pas stockés dans PostgreSQL.

## 7. Points à confirmer

- Les rôles exacts au niveau organisation et leurs permissions.
- Si les conversations privées peuvent être à deux participants seulement ou en groupe.
- La politique de rétention des messages et de l'historique.
- La technologie finale des services Meeting et Notification.
- Le stockage de fichiers avancé (hors périmètre confirmé).
- Les statuts définitifs et leurs transitions métier.
