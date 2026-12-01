package br.com.devgui.asyncnotificationservice.infrastructure.messaging;

import br.com.devgui.asyncnotificationservice.infrastructure.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class NotificationProducer {

    private final String EXCHANGE_NAME = RabbitMQConfig.EXCHANGE_NAME;
    private final String ROUTING_KEY = RabbitMQConfig.ROUTING_KEY;

    private final RabbitTemplate rabbitTemplate;

    public NotificationProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void sendNotification(NotificationMessage message){
        rabbitTemplate.convertAndSend(EXCHANGE_NAME, ROUTING_KEY, message);
    }
}
