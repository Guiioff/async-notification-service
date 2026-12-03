package br.com.devgui.asyncnotificationservice.domain.handler;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class EmailNotificationHandler {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationHandler.class);

    private final NotificationRepository notificationRepository;

    public EmailNotificationHandler(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public void sendEmailNotification(NotificationMessage message) {
        if (notificationRepository.markAsProcessingIfEligible(message.notificationId()) == 0){
            logger.warn("Notification skipped (not eligible or already processed) | notificationId={}", message.notificationId());
            return;
        }

        logger.info("Notification status updated | notificationId={} status={}", message.notificationId(), NotificationStatus.PROCESSING);
        Notification notification = this.getNotificationById(message.notificationId());

        try {
            this.simulateEmailSending(notification);
            this.updateStatus(notification, NotificationStatus.COMPLETED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("Notification processing interrupted | notificationId={}", notification.getId());
            throw new RuntimeException("Notification processing interruped", e);
        } catch (Exception e) {
            logger.warn("Failed to send notification | notificationId={} | reason={}", notification.getId(), e.getMessage());
            throw e;
        }
    }

    public void setNotificationFailed(NotificationMessage message){
        Notification notification = this.getNotificationById(message.notificationId());
        this.updateStatus(notification, NotificationStatus.FAILED);
    }

    public void setNotificationRetrying(NotificationMessage message){
        Notification notification = this.getNotificationById(message.notificationId());
        this.updateStatus(notification, NotificationStatus.RETRYING);
    }

    private void updateStatus(Notification notification, NotificationStatus status){
        if (notification.getStatus().equals(status)){
            return;
        }
        notification.setStatus(status);
        notificationRepository.save(notification);
        logger.info("Notification status updated | notificationId={} status={}", notification.getId(), status);
    }

    private void simulateEmailSending(Notification notification) throws InterruptedException {
        Thread.sleep(10000);

        if (notification.getMessage().toLowerCase().contains("falhar")){
            throw new RuntimeException("Simulated email sending failure");
        }

        logger.info("Email sent successfully | notificationId={} recipient={}", notification.getId(), notification.getRecipient());
    }

    private Notification getNotificationById(UUID id){
        return notificationRepository.findById(id).orElseThrow(
                () -> new RuntimeException("Notification with id " + id + " not found"));
    }
}
