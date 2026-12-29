# Class Diagrams — UML par microservice

Diagrammes de classes UML séparés par responsabilité métier. Les attributs représentent les données du domaine ; les opérations représentent les responsabilités métier attendues, pas nécessairement du code déjà implémenté.

| Microservice | Technologie cible | Diagramme |
|---|---|---|
| Auth | Spring Boot | [auth.mmd](auth.mmd) |
| Gestion | Spring Boot | [gestion.mmd](gestion.mmd) |
| Project | Spring Boot | [project.mmd](project.mmd) |
| Chat | Express.js + Socket.IO | [chat.mmd](chat.mmd) |
| Meeting | À confirmer | [meeting.mmd](meeting.mmd) |
| Notification | À confirmer | [notification.mmd](notification.mmd) |

Les UUID d'autres services sont des références externes, sans association ORM ni clé étrangère inter-service. Les associations dessinées sont internes au service.