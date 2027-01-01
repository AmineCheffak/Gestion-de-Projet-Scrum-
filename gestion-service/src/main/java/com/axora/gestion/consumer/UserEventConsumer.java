package com.axora.gestion.consumer;

import com.axora.gestion.event.UserRegisteredEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class UserEventConsumer {

    @RabbitListener(
            queues = "gestion.user.registered.queue"
    )
    public void handleUserRegistered(UserRegisteredEvent event) {

        log.info("====================================");
        log.info("USER REGISTERED EVENT RECEIVED");
        log.info("User ID: {}", event.userId());
        log.info("Email: {}", event.email());
        log.info("First Name: {}", event.firstName());
        log.info("Last Name: {}", event.lastName());
        log.info("Created At: {}", event.createdAt());
        log.info("====================================");
    }
}