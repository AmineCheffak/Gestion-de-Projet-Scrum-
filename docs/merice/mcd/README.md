# MCD — Modèles conceptuels de données par microservice

> **Statut : conception cible.** Ces diagrammes décrivent les données fonctionnelles prévues ; ils ne prétendent pas que les tables sont déjà déployées. Ils reprennent le découpage Database per Service de l'architecture PFF.

## 1. Vue globale

- [MCD global de l'application](mcd-global.mmd)
- [Dictionnaire de données complet](dictionnaire-donnees.md)

## 2. MCD par microservice

| Microservice | Diagramme | Entités principales |
|---|---|---|
| Auth | [auth.mmd](auth.mmd) | USER, REFRESH_TOKEN, USER_IMAGE |
| Gestion | [gestion.mmd](gestion.mmd) | ORGANIZATION, MEMBERSHIP, INVITATION |
| Project | [project.mmd](project.mmd) | PROJECT, PROJECT_MEMBER, BACKLOG_ITEM, SPRINT, SPRINT_BACKLOG_ITEM, TASK, TASK_HISTORY |
| Chat | [chat.mmd](chat.mmd) | CONVERSATION, CONVERSATION_PARTICIPANT, CHANNEL, MESSAGE, ATTACHMENT |
| Meeting | [meeting.mmd](meeting.mmd) | MEETING, MEETING_PARTICIPANT |
| Notification | [notification.mmd](notification.mmd) | NOTIFICATION, NOTIFICATION_PREFERENCE |

## 3. Conventions de lecture

- PK : identifiant de l'entité.
- FK : référence à une autre entité du même microservice.
- UK : propriété unique.
- Les types du MCD sont des domaines conceptuels (Identifiant, AdresseEmail, RoleUtilisateur, DateHeure, etc.), pas des types SQL.
- Les types SQL, longueurs, nullabilité, contraintes physiques et index sont détaillés dans le MLD.
- o{ : zéro à plusieurs ; || : exactement un ; o| : zéro ou un.

Les diagrammes utilisent Mermaid erDiagram et sont prévisualisables directement dans GitHub.

## 4. Principes de séparation des données

1. Chaque microservice possède sa base et ses entités.
2. Aucun lien FK SQL ne traverse les bases.
3. Les UUID externes sont des références logiques, jamais des FK inter-bases.
4. Les règles métier qui traversent plusieurs services sont garanties par orchestration, événements et contrôles d'autorisation.
5. Pour Chat, un message est rattaché soit à une conversation, soit à un canal ; jamais aux deux. Cette règle XOR doit être imposée par une contrainte SQL CHECK.
6. Pour les pièces jointes, PostgreSQL conserve les métadonnées et MinIO conserve le contenu binaire.

## 5. Correspondance avec les MLD

Le MCD exprime les concepts métier et leurs associations, sans imposer de type SQL. Le MLD transforme ces concepts en tables, colonnes, clés, contraintes et types adaptés au moteur de base de données. Voir [MLD par microservice](../mld/README.md).
