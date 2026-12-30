# Revue technique — Auth Service, MCD/MLD et UML

> Revue statique du contenu du dépôt `main`. Cette revue lit les sources versionnées ; elle ne remplace pas une exécution Maven, les tests d'intégration ni un audit de sécurité dynamique. Les diagrammes Project restent une conception cible : aucun code Project Service n'est présent dans ce dépôt.

## 1. Résumé

- Auth Service possède une architecture Spring Boot en couches : Controllers, Services, Repositories, Entities, DTOs, Security/JWT, stockage local des images.
- Les diagrammes Auth historiques ne correspondaient pas au code : ils omettaient `UserImage`, les rôles, le statut réel, le 2FA et plusieurs classes de service. Les fichiers Auth MCD, MLD et class diagram ont été réalignés sur les sources.
- Les MCD/MLD Project décrivent un bon noyau Scrum, mais nécessitent des contraintes d'intégrité complémentaires et une cohérence stricte des relations optionnelles.
- Les séquences UML sont des scénarios de conception, pas une preuve que les endpoints existent. Plusieurs scénarios utilisent des chemins incomplets ou des opérations non implémentées.

## 2. Auth Service — architecture constatée

### Couches réellement présentes

| Couche | Éléments constatés | Responsabilité |
|---|---|---|
| Controllers | AuthController, UserController, TwoFactorController, UserImageController | HTTP, validation DTO, réponse |
| Services | AuthService, UserService, RefreshTokenService, TwoFactorService, UserImageService | logique métier |
| Repositories | UserRepository, RefreshTokenRepository, UserImageRepository | persistance JPA |
| Entities | User, RefreshToken, UserImage | modèle persistant |
| Security/config | SecurityConfig, JwtConfig, JwtAuthenticationConverterConfig, TotpConfig | JWT, BCrypt, autorisation, TOTP |
| Storage | LocalImageStorageService | stockage image sur disque |
| Response | GlobalResponse, GlobalExceptionResponse, CustomResponseException | format des réponses et erreurs |

### Entités réellement persistées

**User** : id UUID, firstName, lastName, email unique, passwordHash, role, status, createdAt, updatedAt, twoFactorEnabled, twoFactorSecret.

**RefreshToken** : id UUID, token (valeur SHA-256 hashée), expiresAt, revoked booléen, user_id FK, createdAt.

**UserImage** : id UUID, user_id unique (OneToOne), url/chemin relatif, createdAt, updatedAt.

Les relations JPA observées : User 1 — 0..N RefreshToken ; User 1 — 0..1 UserImage. Le fichier image lui-même est sur le filesystem, pas dans la table.

### Endpoints constatés dans les Controllers

| Méthode | Chemin | Accès observé |
|---|---|---|
| POST | /api/v1/auth/register | public |
| POST | /api/v1/auth/login | public |
| POST | /api/v1/auth/2fa/verify | public challenge |
| POST | /api/v1/auth/2fa/setup | authentifié |
| POST | /api/v1/auth/2fa/enable | authentifié |
| POST | /api/v1/auth/2fa/disable | authentifié |
| GET | /api/v1/users/me | authentifié |
| GET | /api/v1/users | ADMIN via @PreAuthorize |
| POST | /api/v1/users | authentifié |
| PUT | /api/v1/users/{id} | propriétaire du profil seulement |
| PATCH | /api/v1/users/{id}/role | ADMIN |
| DELETE | /api/v1/users/{id} | ADMIN |
| GET | /api/v1/users/{id} | propriétaire ou ADMIN |
| POST | /api/v1/users/me/image | authentifié |
| GET | /api/v1/users/me/image | authentifié |
| GET | /api/v1/users/me/image/file | authentifié |
| DELETE | /api/v1/users/me/image | authentifié |

**Écart important :** AuthService contient les méthodes `refresh`, `logout` et `logoutAll`, et SecurityConfig rend POST `/api/v1/auth/refresh` et `/api/v1/auth/logout` publics, mais AuthController ne déclare actuellement aucun mapping pour refresh/logout. `logoutAll` n'a pas non plus de contrôleur. Ces chemins répondent donc probablement 404 tant qu'aucun autre contrôleur n'est ajouté.

## 3. Points à corriger — priorité haute

### A1 — Clé privée JWT absente du dépôt et non fournie au conteneur

`JwtConfig` charge `classpath:keys/private.pem` et `classpath:keys/public.pem`. Le dépôt contient `public.pem`, mais aucun `private.pem` (exclu par .gitignore). Le Dockerfile copie `src` dans l'image, mais docker-compose.yaml ne monte ni ne fournit la clé privée. Le contexte Spring peut donc échouer au démarrage dans un environnement propre.

**Correction recommandée :** ne jamais committer la clé privée. Charger la clé depuis un secret runtime (Docker secret ou fichier monté en lecture seule) et configurer JwtConfig avec un chemin externe. Documenter la génération d'une paire de clés et fournir uniquement une clé publique de développement si nécessaire.

### A2 — Endpoints refresh/logout manquants

Ajouter un AuthController mapping pour POST `/api/v1/auth/refresh` et POST `/api/v1/auth/logout`, valider les DTO RefreshTokenRequest/LogoutRequest et retourner les réponses cohérentes. Définir séparément le comportement de logoutAll (endpoint sécurisé ou action d'administration).

### A3 — Secret TOTP stocké en clair

`User.twoFactorSecret` est stocké directement en base et le setup renvoie le secret/otpauth URI. Chiffrer le secret TOTP au repos avec une clé hors base, protéger fortement l'opération setup et éviter de réafficher le secret après activation.

### A4 — Protection du setup 2FA et authentification récente

Les routes setup/enable/disable nécessitent un JWT grâce à anyRequest().authenticated(). Toutefois, il faut exiger une ré-authentification ou un facteur supplémentaire pour les opérations sensibles, limiter les tentatives OTP et empêcher le rejeu du challenge token pendant sa fenêtre de validité.

### A5 — Autorisation de POST /api/v1/users

Cette route est accessible à tout utilisateur authentifié. Le service force le rôle USER, ce qui évite une élévation directe vers ADMIN, mais il faut confirmer le besoin fonctionnel : si la création de comptes par utilisateurs connectés n'est pas requise, réserver cette opération à ADMIN ou la supprimer.

## 4. Autres améliorations Auth

- **Rotation refresh token concurrente :** valider puis révoquer dans des opérations distinctes peut permettre à deux requêtes concurrentes d'utiliser le même token. Rendre la consommation atomique (UPDATE conditionnel / verrouillage / transaction) et ajouter un test de concurrence.
- **Révocation des sessions :** désactivation/blocage ou changement de mot de passe devrait révoquer les refresh tokens actifs selon la politique retenue.
- **Clés JWT :** le key ID est généré aléatoirement à chaque démarrage. Pour rotation/JWKS multi-instances, utiliser un kid stable associé à la clé et gérer plusieurs clés publiques pendant la rotation.
- **Issuer/audience :** les claims contiennent issuer, mais la validation devrait vérifier explicitement issuer et audience selon le contrat interservices.
- **2FA :** rate limiting, audit des opérations et tests dédiés à TwoFactorService/TwoFactorController sont à ajouter.
- **Images :** valider le contenu réel du fichier (pas uniquement Content-Type et signature partielle), envisager décodage/ré-encodage, et déplacer la suppression du fichier ancien après commit pour éviter une incohérence DB/filesystem en cas de rollback.
- **Configuration :** show-sql et DEBUG pour Spring Security/Web doivent être réservés au profil local. Les secrets DB doivent être fournis par variables ou secrets runtime.
- **Rôles :** COMPANY_ADMIN existe dans Role mais n'a pas de politique métier spécifique dans Auth Service. Les permissions d'organisation doivent être gérées par Gestion Service, pas confondues avec ADMIN global.
- **GlobalExceptionResponse :** journaliser les erreurs inattendues côté serveur avec un identifiant de corrélation, sans exposer de détails internes au client.

## 5. Tests présents et couverture manquante

Fichiers de tests constatés :

| Suite | Méthodes de test repérées | Couverture principale |
|---|---:|---|
| AuthServiceTest | 54 | inscription, validation DTO, login, 2FA challenge/verification, refresh |
| RefreshTokenServiceTest | 11 | création, validation, expiration, révocation, utilisateur bloqué |
| UserServiceTest | 16 | création, recherche, mise à jour, rôle, suppression |
| UserControllerTest | 11 | accès HTTP, JWT simulé, autorisations ADMIN/USER |
| AuthServiceApplicationTests | 1 | chargement du contexte Spring |

Les tests sont surtout unitaires Mockito et un slice MVC pour UserController. Ils ne prouvent pas à eux seuls le bon fonctionnement avec MariaDB réelle.

**Manques visibles :** tests AuthController, TwoFactorController/TwoFactorService, UserImageController/UserImageService/LocalImageStorageService, SecurityConfig/JWT converter, endpoints refresh/logout (qui manquent dans le contrôleur), tests d'intégration DB et tests de migration.

Le workflow GitHub Actions actuel ne lance pas Maven : il cherche un package.json à la racine et un Dockerfile racine. Le Dockerfile Auth est dans auth-service. Il faut ajouter un job Java/Maven qui exécute `./mvnw -B verify` dans `auth-service`, avec une stratégie de clé de test sûre.

**Important :** le fichier AuthServiceApplicationTests charge le contexte complet. En l'absence de private.pem dans le classpath/runtime de test, ce test risque d'échouer. La revue GitHub seule n'a pas exécuté les tests ; leur résultat doit être confirmé par Maven/CI après configuration de la clé.

## 6. MCD / MLD Auth — changements appliqués

Les fichiers `docs/merice/mcd/auth.mmd` et `docs/merice/mld/auth.mmd` reflètent maintenant les trois entités persistantes du code :
- User avec role, status et attributs 2FA ;
- RefreshToken avec token hashé, expiresAt et revoked booléen ;
- UserImage avec user_id unique et chemin de fichier.

Ils ne décrivent pas les clés RSA comme entités de base : ce sont des secrets de configuration runtime.

## 7. Project Service — MCD/MLD cible

Aucun package `project` ni entité Java Project n'est présent dans auth-service ou le reste du dépôt actuel. Le modèle Project est donc une conception cible, pas un mapping JPA vérifié.

### Entités

- Project : propriétaire Organization externe, créateur User externe.
- ProjectMember : relation Project ↔ User externe, rôle Scrum contextuel, joinedAt/leftAt.
- BacklogItem : élément du Product Backlog.
- Sprint : période et objectif Scrum d'un Project.
- SprintBacklogItem : association entre Sprint et BacklogItem avec position.
- Task : appartient à Project ; BacklogItem parent facultatif ; Sprint facultatif ; responsable/créateur User externes.
- TaskHistory : événements de changement liés à Task.

### Contraintes à matérialiser

1. UNIQUE(project_id, user_id) pour les membres (ou index unique partiel si réadhésion historique permise).
2. UNIQUE(sprint_id, backlog_item_id) pour éviter le doublon d'un item dans un sprint.
3. UNIQUE(sprint_id, position) si la position doit être unique dans un sprint.
4. end_date >= start_date pour Project et Sprint.
5. backlog_item_id est nullable sur Task ; le diagramme MLD doit montrer cette relation optionnelle.
6. Le Sprint et le BacklogItem référencés par Task doivent appartenir au même Project que Task.
7. SprintBacklogItem ne peut associer qu'un Sprint et un BacklogItem du même Project.
8. assigned_to_user_id doit être membre actif du Project ; cette référence Auth est externe, donc validée par service/API, pas FK inter-base.
9. Les suppressions doivent préserver TaskHistory et l'historique de participation selon la politique métier.

Les contraintes inter-lignes/projets ne sont pas toutes exprimables par une simple FK : les appliquer dans le domaine/service et, si nécessaire, via contraintes/trigger DB.

## 8. UML — cohérence et limites

- Le diagramme de classes Auth a été réaligné avec User, RefreshToken, UserImage, les Controllers et les Services réellement présents.
- Les séquences restent des scénarios d'architecture cible. Elles doivent être distinguées des endpoints confirmés dans les Controllers.
- `docs/uml/sequence/01-authentication.md` décrit refresh/logout, mais ces routes ne sont pas encore mappées dans AuthController.
- `docs/uml/sequence/12-user-profile.md` contient PATCH `/users/me` et change-password, alors que le code expose PUT `/api/v1/users/{id}` et ne contient pas de change-password endpoint.
- Le README UML référençait `use-case-corrected.mmd` et `class-domain-corrected.mmd` qui n'étaient pas présents dans l'arbre Git au moment de la revue ; ces liens doivent être réparés ou les fichiers ajoutés.
- Les diagrammes de classes Gestion/Chat/Meeting/Notification/Project décrivent des contrats métier cibles, pas des classes implémentées actuellement.

## 9. Commandes de validation locales

Depuis le dossier `auth-service` :

```bash
./mvnw -B clean test
./mvnw -B verify
```

Pour lancer le conteneur, fournir d'abord les variables de `.env` et la clé privée JWT via le mécanisme secret runtime prévu. Le Compose actuel ne configure pas encore le montage de la clé privée.

