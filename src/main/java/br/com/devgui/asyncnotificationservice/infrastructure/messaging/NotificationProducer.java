package br.com.devgui.asyncnotificationservice.infrastructure.messaging;

import br.com.devgui.asyncnotificationservice.infrastructure.config.RabbitMQConfig;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class NotificationProducer {

    private final RabbitTemplate rabbitTemplate;

    public NotificationProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void sendNotification(NotificationMessage payload){
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE_NAME,
                RabbitMQConfig.ROUTING_KEY,
                payload);
    }

    public void sendToRetry(NotificationMessage payload, int count, long delayMs){
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE_NAME,
                RabbitMQConfig.RETRY_ROUTING_KEY,
                payload, message -> {
                    MessageProperties props = message.getMessageProperties();
                    props.setHeader("x-retry-count", count);
                    props.setExpiration(String.valueOf(delayMs));
                    return message;
                });
    }
}
