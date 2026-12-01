package br.com.devgui.asyncnotificationservice.infrastructure.messaging;

import br.com.devgui.asyncnotificationservice.domain.handler.EmailNotificationHandler;
import br.com.devgui.asyncnotificationservice.infrastructure.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationConsumer {

    private static final Logger logger = LoggerFactory.getLogger(NotificationConsumer.class);

    private final EmailNotificationHandler emailNotificationHandler;

    public NotificationConsumer(EmailNotificationHandler emailNotificationHandler) {
        this.emailNotificationHandler = emailNotificationHandler;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    public void receiveNotification(NotificationMessage message){
        logger.info("Received noitification with id: {}", message.notificationId());
        emailNotificationHandler.sendEmailNotification(message);
    }
}
