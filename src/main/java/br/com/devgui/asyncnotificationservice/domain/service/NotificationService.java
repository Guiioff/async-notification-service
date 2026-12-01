package br.com.devgui.asyncnotificationservice.domain.service;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationProducer;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationProducer notificationProducer;

    public NotificationService(NotificationRepository notificationRepository, NotificationProducer notificationProducer) {
        this.notificationRepository = notificationRepository;
        this.notificationProducer = notificationProducer;
    }

    public Notification send(Notification notification) {
        notification.setStatus(NotificationStatus.PENDING);
        Notification savedNotification = notificationRepository.save(notification);

        NotificationMessage message = new NotificationMessage(
                savedNotification.getId(),
                savedNotification.getRecipient(),
                savedNotification.getSubject(),
                savedNotification.getMessage());
        notificationProducer.sendNotification(message);

        return savedNotification;
    }

    public Notification getById(UUID id) {
        return notificationRepository.findById(id).orElseThrow(
                () -> new RuntimeException("Notification with id " + id + " not found"));
    }
}
