# UML — Revue et conception de la plateforme

> Les diagrammes sources transmis sont des supports de conception. Cette revue identifie les corrections nécessaires ; elle ne signifie pas que le modèle est déjà implémenté.

## 1. Diagrammes disponibles
- Cas d'utilisation : Master Admin, Company Admin et Employee ; authentification, gestion des entreprises/établissements, employés, projets, communication, notifications et paiement.
- Classes : Utilisateur, Master Admin, Company Admin, Employee, Établissement, Company, École, Project, Task, status, Notification, Message, Call, Payment et posts.

## 2. Revue du diagramme de cas d'utilisation

### Corrections
1. **Authentification :** S'inscrire ne doit pas être une extension systématique de l'authentification. Ce sont des cas distincts ; préciser qui peut créer un compte.
2. **include / extend :** include va du cas principal vers le cas inclus (obligatoire). extend va du cas d'extension vers le cas de base (conditionnel). Revoir les flèches autour d'Authentification.
3. **Invitation :** séparer Inviter un employé, Consulter l'invitation, Accepter l'invitation et Refuser l'invitation. L'acceptation/refus est une action de l'Employee.
4. **Paiement :** le cahier des charges indique que les abonnements/offres commerciales sont hors périmètre V1. Si le paiement de création d'entreprise est obligatoire, préciser son objectif et ses règles ; sinon retirer ce cas de V1.
5. **Communication :** distinguer messages privés, canaux, appels audio/vidéo et partage d'écran.
6. **Acteurs :** vérifier si Master Admin hérite réellement des droits Company Admin. La généralisation d'acteur doit correspondre à une vraie relation fonctionnelle.

## 3. Revue du diagramme de classes

- Utilisateur.password ne doit jamais représenter un mot de passe en clair. Utiliser passwordHash.
- Un seul role: ENUM sur Utilisateur ne suffit pas si le rôle varie selon entreprise/projet.
- Ajouter Membership entre User et Organization, avec rôle et statut.
- Ajouter ProjectMember entre User et Project, avec rôle projet et date d'adhésion.
- Employee, CompanyAdmin et MasterAdmin ne doivent pas nécessairement être des sous-classes persistées de User. Préférer un compte User unique et des rôles contextualisés.
- Vérifier les cardinalités User–Notification, User–Message, Project–Task et Organization–Membership.
- Task.status doit être un enum ou une relation vers un référentiel, pas les deux sans justification.
- Ajouter selon les règles métier : createdAt, updatedAt, dueDate, priority, assignedTo et sprintId.
- Call devrait être lié à Meeting/CallSession et à ses participants.
- Message devrait être lié à Conversation ou Channel, à son expéditeur et éventuellement à ses pièces jointes.
- Payment ne doit rester que si le paiement est confirmé dans le périmètre fonctionnel.

## 4. Modèle de domaine cible (proposition)

~~~mermaid
classDiagram
    class User {
      +UUID id
      +String firstName
      +String lastName
      +String email
      +String passwordHash
      +AccountStatus status
      +DateTime createdAt
    }
    class Organization {
      +UUID id
      +String name
      +OrganizationType type
      +DateTime createdAt
    }
    class Membership {
      +UUID id
      +OrganizationRole role
      +MembershipStatus status
      +DateTime joinedAt
    }
    class Invitation {
      +UUID id
      +String email
      +String tokenHash
      +DateTime expiresAt
      +InvitationStatus status
    }
    class Project {
      +UUID id
      +String name
      +String description
      +DateTime createdAt
    }
    class ProjectMember {
      +UUID id
      +ProjectRole role
      +DateTime joinedAt
    }
    class Sprint {
      +UUID id
      +String goal
      +Date startDate
      +Date endDate
      +SprintStatus status
    }
    class Task {
      +UUID id
      +String title
      +String description
      +TaskStatus status
      +TaskPriority priority
      +Date dueDate
    }
    class Conversation {
      +UUID id
      +ConversationType type
    }
    class Channel {
      +UUID id
      +String name
      +ChannelVisibility visibility
    }
    class Message {
      +UUID id
      +String content
      +DateTime sentAt
      +DateTime editedAt
    }
    User "1" -- "0..*" Membership
    Organization "1" -- "0..*" Membership
    Organization "1" -- "0..*" Invitation
    User "0..1" -- "0..*" Invitation : inviter
    Organization "1" -- "0..*" Project
    User "1" -- "0..*" ProjectMember
    Project "1" -- "0..*" ProjectMember
    Project "1" -- "0..*" Sprint
    Sprint "0..1" -- "0..*" Task
    Project "1" -- "0..*" Task
    User "1" -- "0..*" Task : assignee
    Conversation "1" -- "0..*" Message
    User "1" -- "0..*" Message : sender
    Channel "1" -- "0..*" Message
~~~

Ce modèle est une proposition logique. Les entités seront réparties entre services et ne doivent pas être partagées comme classes ORM entre microservices.

## 5. Séquences métier prioritaires

### Authentification
1. Client envoie les identifiants au Gateway.
2. Gateway route vers Auth.
3. Auth vérifie le compte et le hash du mot de passe.
4. Auth émet les tokens.
5. Gateway retourne la réponse ; aucune mise en cache des tokens.

### Invitation employé
1. Company Admin demande une invitation.
2. Gestion vérifie son rôle et son appartenance à l'entreprise.
3. Gestion enregistre l'invitation et publie EmployeeInvited après commit.
4. Notification envoie l'e-mail.
5. Employee accepte ou refuse via le token d'invitation.
6. Gestion vérifie token, expiration et usage unique, puis crée Membership si accepté.

### Envoi d'un message
1. Utilisateur ouvre une connexion Socket.IO authentifiée.
2. Chat vérifie l'accès à la conversation ou au canal.
3. Chat persiste le message.
4. Chat émet l'événement aux membres autorisés.
5. Notification peut consommer MessageCreated selon les préférences.

## 6. Règles UML
- Nommer les messages avec verbe + objet : createInvitation(), acceptInvitation().
- Utiliser alt pour succès/échec, opt pour une étape facultative et loop pour répétition.
- Les appels suivent le sens réel ; les réponses peuvent être en pointillés.
- Une boîte noire SMTP/fournisseur e-mail est une lifeline séparée ; ne pas la confondre avec l'acteur Employee.
- Les séquences montrent les interactions, pas toutes les méthodes de classes.

## 7. Images des diagrammes
Les images UML transmises dans la conversation ne sont pas encore versionnées dans le dépôt. Les ajouter dans docs/uml/images/ avec des noms explicites (use-case.png et class-diagram.png), puis les référencer ici pour garder une documentation reproductible.
