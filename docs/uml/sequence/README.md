# Sequence Diagrams — PFF

> **Statut : conception fonctionnelle et technique cible.** Ces séquences décrivent les scénarios attendus à partir du cahier des charges et de l'architecture proposée. Elles ne signifient pas que les endpoints ou microservices sont déjà implémentés.

## 1. Architecture de référence

Les diagrammes utilisent les lifelines suivantes : React + TypeScript, Spring Cloud Gateway, Auth Service (Spring Boot), Gestion Service (Spring Boot), Project Service (Spring Boot), Chat Service (Express.js + Socket.IO), Meeting Service (technologie à confirmer), Notification Service (technologie à confirmer), PostgreSQL par service, Redis, RabbitMQ, SMTP et LiveKit/WebRTC.

Les services ne lisent jamais directement les bases des autres services. Les références utilisateur/organisation/projet sont validées par API interne ou événement. Le Gateway route et applique les filtres transversaux ; les autorisations métier sont revérifiées par le service propriétaire.

## 2. Catalogue des scénarios

| # | Domaine | Scénarios couverts | Source |
|---:|---|---|---|
| 01 | Authentification | Inscription, login, refresh token, logout | [01-authentication.mmd](01-authentication.mmd) |
| 02 | Organisation | Création workspace, consultation/modification, contrôle multi-tenant | [02-organization-workspace.mmd](02-organization-workspace.mmd) |
| 03 | Invitations | Envoi e-mail, acceptation, refus, expiration/révocation | [03-invitations-membership.mmd](03-invitations-membership.mmd) |
| 04 | Projets/équipe | Création projet, ajout membre après acceptation, consultation/modification/archivage | [04-project-team.mmd](04-project-team.mmd) |
| 05 | Product Backlog | CRUD item, priorité et réordonnancement | [05-product-backlog.mmd](05-product-backlog.mmd) |
| 06 | Sprints | Création, Sprint Backlog, démarrage et clôture | [06-sprints.mmd](06-sprints.mmd) |
| 07 | Tâches & historique | Création/assignation, transition, audit et consultation historique | [07-tasks-history.mmd](07-tasks-history.mmd) |
| 08 | Chat | Messages privés, canaux publics/privés, adhésion et chat projet | [08-chat-messaging.mmd](08-chat-messaging.mmd) |
| 09 | Réunions | Planification, rejoindre audio/vidéo, partage écran, quitter/terminer | [09-meetings-calls.mmd](09-meetings-calls.mmd) |
| 10 | Scrum & notifications | Événements Scrum, publication/consommation RabbitMQ, lecture notification | [10-scrum-events-notifications.mmd](10-scrum-events-notifications.mmd) |
| 11 | Administration & sécurité | Retrait employé, gestion Master Admin, refus cross-tenant | [11-membership-admin-security.mmd](11-membership-admin-security.mmd) |\n| 12 | Profil utilisateur | Consultation/modification profil, changement mot de passe | [12-user-profile.mmd](12-user-profile.mmd) |\n| 13 | Membres & rôles | Liste membres, changement rôle, départ volontaire | [13-organization-members-roles.mmd](13-organization-members-roles.mmd) |\n| 14 | Messages & préférences | Messages de canal, historique/lecture, préférences notification | [14-channel-messages-preferences.mmd](14-channel-messages-preferences.mmd) |

## 3. Règles communes représentées

- Les branches succès/échec sont explicites.
- Les opérations d'écriture sont persistées avant de confirmer le succès au client.
- Les événements RabbitMQ sont publiés après commit ; un Transactional Outbox est recommandé pour éviter la perte d'événements.
- Les consommateurs RabbitMQ doivent être idempotents, avec retry borné et Dead Letter Queue.
- Les tokens, mots de passe et contenus privés ne sont pas mis dans Redis cache par défaut.
- Les contrôles d'accès sont côté serveur, y compris avant les requêtes DB et les émissions Socket.IO.
- Les fichiers, si activés en V1, sont stockés dans MinIO ; le contenu binaire ne passe pas par RabbitMQ.

## 4. Points métier à confirmer avant implémentation

Le cahier des charges identifie sept points qui ne doivent pas être transformés en règles définitives sans validation :

1. **Invitation par Product Owner :** les séquences attribuent l'invitation au Scrum Master / rôle autorisé, conformément à la piste proposée ; confirmer si PO peut aussi inviter.
2. **Départ d'un employé :** séquence proposée = révoquer accès, garder compte et historique.
3. **Chat de projet :** séquence proposée = espace distinct des canaux généraux, membres du projet autorisés automatiquement.
4. **Appel depuis conversation :** séquence de réunion couvre le join par réunion ; confirmer le raccourci d'appel depuis conversation privée.
5. **Fichiers/images :** MinIO est prévu dans l'architecture, mais activation fonctionnelle V1 à confirmer.
6. **Rôles par projet :** le modèle permet à un même utilisateur d'avoir des rôles différents dans différents projets.
7. **Master Admin :** administration globale ne signifie pas accès libre aux messages privés ; permissions exactes à définir et auditer.

## 5. Limites et éléments hors périmètre

- Paiement, abonnement et offres commerciales sont hors V1 selon le cahier des charges.
- Intégrations externes et application mobile ne sont pas confirmées.
- Meeting et Notification restent sans langage/framework fixé dans le System Design.
- Les endpoints indiqués sont des routes proposées ; ils doivent être harmonisés avec les contrôleurs réellement développés.
- Les appels WebRTC/LiveKit supposent que la signalisation, les permissions de room et la gestion des webhooks soient configurées.

## 6. Relation avec les autres diagrammes

- [Use Case](../use-case-corrected.mmd)
- [Class / Domain Model](../class-domain-corrected.mmd)
- [MLD par microservice](../mld/README.md)
- [System Design](../../architecture/system-design.md)
