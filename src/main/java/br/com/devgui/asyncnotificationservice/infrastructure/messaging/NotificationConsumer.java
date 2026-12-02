package br.com.devgui.asyncnotificationservice.infrastructure.messaging;

import br.com.devgui.asyncnotificationservice.domain.handler.EmailNotificationHandler;
import br.com.devgui.asyncnotificationservice.infrastructure.config.RabbitMQConfig;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class NotificationConsumer {

    private static final Logger logger = LoggerFactory.getLogger(NotificationConsumer.class);

    private final EmailNotificationHandler emailNotificationHandler;

    public NotificationConsumer(EmailNotificationHandler emailNotificationHandler) {
        this.emailNotificationHandler = emailNotificationHandler;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    public void receiveNotification(NotificationMessage message, Channel channel,
                                    @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        logger.info("Received noitification with id: {}", message.notificationId());
        try {
            emailNotificationHandler.sendEmailNotification(message);
            channel.basicAck(tag, false);
        } catch (Exception e){
            channel.basicNack(tag, false, false);
        }
    }
}
