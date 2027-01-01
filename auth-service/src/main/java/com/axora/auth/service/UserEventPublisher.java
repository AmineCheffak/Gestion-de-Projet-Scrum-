package com.axora.auth.service;

import com.axora.auth.config.RabbitMQConfig;
import com.axora.auth.event.UserRegisteredEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserEventPublisher {

    private static final String USER_REGISTERED_ROUTING_KEY =
            "user.registered";

    private final RabbitTemplate rabbitTemplate;

    public void publishUserRegistered(UserRegisteredEvent event) {

        log.info("Publishing UserRegisteredEvent: {}", event.userId());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.USER_EXCHANGE,
                USER_REGISTERED_ROUTING_KEY,
                event
        );

        log.info("UserRegisteredEvent sent: {}", event.userId());
    }
}