# Messages de canal et préférences de notification

## 1. Envoyer un message dans un canal

```mermaid
sequenceDiagram
    autonumber
    actor U as Membre du canal
    participant FE as React App
    participant GW as Gateway
    participant WS as Socket.IO
    participant CHAT as Chat Service (Express)
    participant DB as Chat DB
    participant MQ as RabbitMQ
    U->>FE: Rédige message dans canal
    FE->>WS: sendChannelMessage(channelId, content)
    WS->>CHAT: Authenticated socket event
    CHAT->>DB: Vérifie appartenance au canal et droits d'écriture
    alt Canal privé sans accès / utilisateur retiré
        CHAT-->>WS: 403 error acknowledgement
        WS-->>FE: Envoi refusé
    else Accès autorisé
        CHAT->>DB: INSERT message(channelId, senderId, content)
        DB-->>CHAT: Message persisted
        CHAT-->>WS: MessageCreated
        WS-->>FE: Ack expéditeur
        WS-->>FE: Diffusion aux membres connectés autorisés
        CHAT-->>MQ: ChannelMessageCreated
    end
```

## 2. Lire l'historique et marquer comme lu

```mermaid
sequenceDiagram
    autonumber
    actor U as Membre
    participant FE as React App
    participant GW as Gateway
    participant CHAT as Chat Service
    participant DB as Chat DB
    U->>FE: Ouvre canal/conversation
    FE->>GW: GET /chat/{resourceId}/messages?cursor=...
    GW->>CHAT: Request + JWT
    CHAT->>DB: Vérifie accès puis charge messages paginés
    alt Accès refusé
        CHAT-->>FE: 403 / 404
    else Autorisé
        CHAT-->>FE: 200 + messages
        U->>FE: Consulte les nouveaux messages
        FE->>CHAT: Socket event markRead(resourceId, lastMessageId)
        CHAT->>DB: Enregistre read cursor / receipt
        CHAT-->>FE: Read acknowledgement
    end
```

## 3. Gérer les préférences de notification

```mermaid
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant FE as React App
    participant GW as Gateway
    participant NS as Notification Service
    participant DB as Notification DB
    U->>FE: Ouvre paramètres notifications
    FE->>GW: GET /notification-preferences
    GW->>NS: Request + JWT
    NS->>DB: SELECT preferences WHERE user_id=currentUser
    DB-->>NS: Préférences
    NS-->>FE: 200 + settings
    U->>FE: Active/désactive email ou push par type
    FE->>GW: PUT /notification-preferences
    GW->>NS: Update preferences + JWT
    NS->>DB: UPSERT preferences pour currentUser
    NS-->>FE: 200 + settings enregistrés
```
