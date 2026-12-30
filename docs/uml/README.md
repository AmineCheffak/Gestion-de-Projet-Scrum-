# UML — Revue et conception de la plateforme

 > Les diagrammes sources sont conservés comme références. Les versions corrigées ci-dessous sont des modèles de conception ; elles ne prouvent pas que les fonctionnalités sont implémentées. La revue statique du code Auth et des modèles de données est disponible dans [Revue technique Auth, MCD/MLD et UML](../reviews/auth-service-and-data-model-review.md).

## 1. Diagrammes sources reçus

Les images d'origine sont les deux diagrammes transmis pour cette revue :
- Diagramme de cas d'utilisation : acteurs Master Admin, Company Admin et Employee ; gestion des entreprises/établissements, employés, projets, communication, notifications, authentification et paiement.
- Diagramme de classes : Utilisateur, Master Admin, CompanyAdmin, Employee, Établissement, Company, École, Project, Task, status, Notification, Message, Call, Payment et posts.

> Les fichiers image source ne sont pas encore présents dans le dépôt. Les références publiques ne doivent être ajoutées qu'après leur téléversement effectif dans ce dépôt, afin d'éviter des URLs cassées.

## 2. Diagramme de cas d'utilisation corrigé

Source éditable : [use-case-corrected.mmd](use-case-corrected.mmd)

Corrections appliquées :
1. Inscription et connexion sont deux cas distincts ; l'inscription n'est pas un extend de l'authentification.
2. L'authentification est une précondition des opérations protégées, pas un include dessiné vers chaque cas.
3. Invitation séparée en Inviter, Consulter, Accepter et Refuser. L'employé accepte/refuse avec une invitation valide.
4. Les rôles Scrum sont distingués des rôles de plateforme : Product Owner, Scrum Master et Developer sont des rôles fonctionnels ; Master Admin est l'administrateur général.
5. Communication séparée en messages privés, canaux, appels audio/vidéo et partage d'écran.
6. Paiement retiré du périmètre V1 : le cahier des charges exclut les abonnements et offres commerciales (§1.8, page 5).

Le diagramme corrigé est une vue fonctionnelle simplifiée. Avant de le redessiner dans StarUML, ajouter les frontières et associations d'acteurs exactes selon les droits validés par le Product Owner. En particulier, ne pas supposer que Company Admin et Scrum Master sont automatiquement le même rôle.

## 3. Diagramme de classes global corrigé

Source éditable : [class-domain-corrected.mmd](class-domain-corrected.mmd)

Corrections :
- Remplacer Utilisateur par User et password par passwordHash.
- Supprimer l'héritage de persistance User → MasterAdmin/CompanyAdmin/Employee ; les droits sont portés par des rôles contextuels.
- Ajouter Membership (User ↔ Organization) et ProjectMember (User ↔ Project).
- Modéliser Company / École comme types d'Organization si leurs propriétés communes sont identiques.
- Remplacer le statut Task ambigu par un enum métier ; enrichir les éléments du backlog avec priorité, échéance, responsable et historique.
- Relier les messages à une Conversation ou à un Channel et à un expéditeur.
- Relier les appels à une Meeting et à des participants.
- Ne conserver Payment que si un paiement transactionnel est confirmé dans le périmètre.

## 4. Revue de cohérence avec le code Auth

Le diagramme de classes [Auth](class/auth.mmd) est aligné sur les classes persistantes et les services réellement présents. Les séquences [Authentification](sequence/01-authentication.md) et [Profil utilisateur](sequence/12-user-profile.md) distinguent les endpoints présents des méthodes de service dont le mapping HTTP manque encore (refresh/logout). Les autres séquences restent des scénarios cible pour les microservices non implémentés.

## 5. Diagrammes de classes par microservice

Les diagrammes de classes détaillés sont séparés par service dans [UML / Class Diagrams](class/README.md) : Auth, Gestion, Project, Chat, Meeting et Notification.

## 6. MCD global et dictionnaire de données

Le **MCD global** et les six **MCD par microservice** décrivent les entités métier et leurs associations :
- [Index des MCD par service](../merice/mcd/README.md)
- [MCD global — diagramme Mermaid](../merice/mcd/mcd-global.mmd)
- [Dictionnaire de données — attributs, règles et cardinalités](../merice/mcd/dictionnaire-donnees.md)

| Service | MCD |
|---|---|
| Auth | [auth.mmd](../merice/mcd/auth.mmd) |
| Gestion | [gestion.mmd](../merice/mcd/gestion.mmd) |
| Project | [project.mmd](../merice/mcd/project.mmd) |
| Chat | [chat.mmd](../merice/mcd/chat.mmd) |
| Meeting | [meeting.mmd](../merice/mcd/meeting.mmd) |
| Notification | [notification.mmd](../merice/mcd/notification.mmd) |

Le modèle couvre Auth, Gestion, Project, Chat, Meeting et Notification. Payment est exclu de la V1 conformément au cahier des charges. Les diagrammes sont conceptuels ; les détails SQL, index et contraintes d'implémentation sont définis dans les MLD.

## 7. MLD par microservice

Les modèles logiques et les tables sont documentés dans [MLD par microservice](../merice/mld/README.md).

| Service | Stack cible | MLD |
|---|---|---|
| Auth | Spring Boot | [auth](../merice/mld/auth.mmd) |
| Gestion | Spring Boot | [gestion](../merice/mld/gestion.mmd) |
| Project | Spring Boot | [project](../merice/mld/project.mmd) |
| Chat | Express.js + Socket.IO | [chat](../merice/mld/chat.mmd) |
| Meeting | À confirmer | [meeting](../merice/mld/meeting.mmd) |
| Notification | À confirmer | [notification](../merice/mld/notification.mmd) |

Chaque service est propriétaire de ses données. Il n'existe aucune clé étrangère entre bases de microservices ; les UUID d'autres services sont des références externes validées par API ou événements.

## 8. Séquences détaillées

Le catalogue complet des scénarios et les diagrammes de séquence détaillés sont disponibles dans [Sequence Diagrams](sequence/README.md). Il couvre l'authentification, les organisations, les invitations, les projets, Scrum, les tâches, le chat, les réunions, les notifications et l'administration.

## 9. Séquences métier à couvrir

### Authentification
1. Le client envoie les identifiants au Gateway.
2. Le Gateway route vers Auth.
3. Auth vérifie le compte et le hash du mot de passe.
4. Auth émet les tokens ; les tokens ne sont jamais mis en cache.

### Invitation employé
1. Company Admin ou rôle autorisé demande une invitation.
2. Gestion vérifie le rôle et l'appartenance à l'organisation.
3. Gestion enregistre l'invitation avec token hashé et date d'expiration.
4. Après commit, Gestion publie EmployeeInvited via RabbitMQ.
5. Notification envoie l'e-mail.
6. L'employé accepte/refuse avec le token ; Gestion contrôle expiration et usage unique, puis crée Membership si acceptée.

### Envoi d'un message
1. L'utilisateur ouvre une connexion Socket.IO authentifiée.
2. Chat vérifie son accès à la conversation ou au canal.
3. Chat persiste le message.
4. Chat émet le message aux seuls membres autorisés.
5. Notification peut consommer MessageCreated selon les préférences.

## 10. Règles UML
- include : flèche en pointillés du cas principal vers le cas inclus, obligatoire.
- extend : flèche en pointillés du cas d'extension vers le cas de base, conditionnel.
- Utiliser alt pour succès/échec, opt pour une étape facultative et loop pour répétition dans les séquences.
- Une lifeline SMTP est un système externe, distinct de l'acteur Employee.
- Les diagrammes de séquence montrent les interactions, pas toutes les méthodes des classes.

## 11. Références au cahier des charges
Le cahier des charges décrit les organisations cibles et l'isolation multi-tenant (pages 3–4), les rôles et niveaux (page 4), les invitations et statuts (page 4), puis le périmètre V1 et les éléments hors périmètre (page 5). Il confirme aussi que le compte personnel reste distinct de l'appartenance à une organisation et que l'historique est conservé après retrait d'accès (page 4).
