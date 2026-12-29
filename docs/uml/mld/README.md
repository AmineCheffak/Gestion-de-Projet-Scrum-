# MLD par microservice

> Modèle logique cible (proposition), dérivé du périmètre fonctionnel du PFF. Types SQL indicatifs pour PostgreSQL.

## Règles communes
- Identifiants UUID générés côté service ; dates en UTC (TIMESTAMPTZ).
- Chaque microservice possède sa base/schéma et ses migrations.
- Aucune clé étrangère entre bases de microservices. Les identifiants externes (user_id, organization_id, project_id) sont des références logiques vérifiées par API interne ou événement.
- Les rôles sont contextuels : rôle d'organisation dans MEMBERSHIPS, rôle projet dans PROJECT_MEMBERS.
- Chaque service vérifie l'autorisation et l'isolation multi-tenant côté serveur.

## Services
| Service | Technologie cible | Tables | MLD |
|---|---|---|---|
| Auth | Spring Boot | USERS, REFRESH_TOKENS | [auth.mmd](auth.mmd) |
| Gestion | Spring Boot | ORGANIZATIONS, MEMBERSHIPS, INVITATIONS | [gestion.mmd](gestion.mmd) |
| Project | Spring Boot | PROJECTS, PROJECT_MEMBERS, SPRINTS, BACKLOG_ITEMS, SPRINT_BACKLOG_ITEMS, TASK_HISTORY | [project.mmd](project.mmd) |
| Chat | Express.js + Socket.IO | CONVERSATIONS, CONVERSATION_PARTICIPANTS, CHANNELS, MESSAGES, ATTACHMENTS | [chat.mmd](chat.mmd) |
| Meeting | Technologie à confirmer | MEETINGS, MEETING_PARTICIPANTS | [meeting.mmd](meeting.mmd) |
| Notification | Technologie à confirmer | NOTIFICATIONS, NOTIFICATION_PREFERENCES | [notification.mmd](notification.mmd) |

## Décisions et contraintes
1. Auth possède l'identité et les identifiants. Stocker uniquement password_hash, jamais le mot de passe en clair.
2. Gestion possède les organisations, adhésions et invitations. Une acceptation valide crée une adhésion active.
3. Project possède les projets, membres, sprints, éléments du Product Backlog et leur placement dans le Sprint Backlog.
4. Chat impose qu'un message appartienne soit à une conversation, soit à un canal (exactement un des deux). Vérifier l'appartenance avant lecture ou émission Socket.IO.
5. Meeting gère la planification et les participants ; WebRTC/LiveKit transporte l'audio, la vidéo et le partage d'écran.
6. Notification conserve les notifications applicatives et préférences ; RabbitMQ peut déclencher l'envoi e-mail.
7. Payment n'est pas modélisé en V1 : le cahier des charges place abonnements et offres commerciales hors périmètre (Rapport PFF, §1.8, page 5). Ne créer un PaymentService que si un paiement transactionnel est confirmé.

## Contraintes SQL à prévoir
- USERS.email unique, normalisé en minuscules.
- MEMBERSHIPS (user_id, organization_id) unique.
- PROJECT_MEMBERS (project_id, user_id) unique.
- Invitation à usage unique, expiration vérifiée et token stocké sous forme de hash.
- Un élément de backlog appartient à un seul projet.
- Un message doit avoir exactement un parent : conversation XOR channel (CHECK constraint).
- Le tenantId fourni par le client ne suffit jamais à autoriser l'accès.

> Ce MLD est une proposition de conception, pas une preuve que les services ou tables sont déjà implémentés.
