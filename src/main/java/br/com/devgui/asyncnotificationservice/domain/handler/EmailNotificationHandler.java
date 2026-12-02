package br.com.devgui.asyncnotificationservice.domain.handler;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class EmailNotificationHandler {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationHandler.class);

    private final NotificationRepository notificationRepository;

    public EmailNotificationHandler(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public void sendEmailNotification(NotificationMessage message) {
        Notification notification = notificationRepository.findById(message.notificationId()).orElseThrow(
                () -> new RuntimeException("Notification with id " + message.notificationId() + " not found"));
        this.updateStatus(notification, NotificationStatus.PROCESSING);

        try {
            this.simulateEmailSending(notification);
            this.updateStatus(notification, NotificationStatus.COMPLETED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            this.updateStatus(notification, NotificationStatus.FAILED);
            logger.error("Interrupted while processing notification: {}", notification.getId());
            throw new RuntimeException("Notification processing interruped", e);
        } catch (Exception e) {
            this.updateStatus(notification, NotificationStatus.FAILED);
            logger.error("FAILED notification with id: {} - {}", notification.getId(), e.getMessage());
            throw e;
        }
    }

    private void updateStatus(Notification notification, NotificationStatus status){
        notification.setStatus(status);
        notificationRepository.save(notification);
        logger.info("Notification {} status updated to {}", notification.getId(), status);
    }

    private void simulateEmailSending(Notification notification) throws InterruptedException {
        Thread.sleep(10000);

        if (notification.getMessage().toLowerCase().contains("falhar")){
            throw new RuntimeException("Simulated email sending failure");
        }

        logger.info("Email sent to {} (notificationId={})", notification.getRecipient(), notification.getId());
    }

}
