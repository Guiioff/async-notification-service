package br.com.devgui.asyncnotificationservice.domain.service;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infraestructure.repository.NotificationRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public Notification send(Notification notification) {
        notification.setStatus(NotificationStatus.PENDING);
        return notificationRepository.save(notification);
    }

    public Notification getById(UUID id) {
        return notificationRepository.findById(id).orElseThrow(
                () -> new RuntimeException("Notification with id " + id + " not found"));
    }
}
