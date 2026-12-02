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
import java.util.Random;

@Component
public class NotificationConsumer {

    private final int MAX_RETRY = 3;
    private final int BASE_DELAY_SECONDS = 6;

    private static final Logger logger = LoggerFactory.getLogger(NotificationConsumer.class);

    private final EmailNotificationHandler emailNotificationHandler;
    private final NotificationProducer notificationProducer;

    public NotificationConsumer(EmailNotificationHandler emailNotificationHandler, NotificationProducer notificationProducer) {
        this.emailNotificationHandler = emailNotificationHandler;
        this.notificationProducer = notificationProducer;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    public void receiveNotification(
            NotificationMessage message, Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long tag,
            @Header(name = "x-retry-count", required = false, defaultValue = "0") int retryCount) throws IOException {
        logger.info("Notification received | notificationId={} attempt={}", message.notificationId(), retryCount + 1);
        try {
            emailNotificationHandler.sendEmailNotification(message);
            channel.basicAck(tag, false);
            logger.info("Notification acknowledged | notificationId={}", message.notificationId());
        } catch (Exception e){
            if (retryCount < MAX_RETRY){
                long delayMs = this.calculateDelayMs(retryCount);
                notificationProducer.sendToRetry(message, retryCount + 1, delayMs);
                logger.warn("Scheduling notification retry | notificationId={} retry={}/{} delayMs={}", message.notificationId(), retryCount + 1, MAX_RETRY, delayMs);
                channel.basicAck(tag, false);
            } else {
                emailNotificationHandler.setNotificationFailed(message);
                logger.error("Max retries exceeded, routing to DLQ | notificationId={} retries={}", message.notificationId(), retryCount);
                channel.basicNack(tag, false, false);
            }
        }
    }

    private long calculateDelayMs(int retryCount){
        Random random = new Random();
        int jitter = random.nextInt(5, 10);

        int delaySeconds = (int) (BASE_DELAY_SECONDS * Math.pow(2, retryCount) + jitter);
        return delaySeconds * 1000;
    }
}
