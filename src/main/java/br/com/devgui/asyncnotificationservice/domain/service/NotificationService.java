package br.com.devgui.asyncnotificationservice.domain.service;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.outbox.OutboxEvent;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.OutboxRepository;
import br.com.devgui.asyncnotificationservice.infrastructure.outbox.OutboxStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.UUID;

@Service
@Profile("api")
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationRepository notificationRepository, OutboxRepository outboxRepository, ObjectMapper objectMapper) {
        this.notificationRepository = notificationRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Notification send(Notification notification, String idempotencyKey) {
        Optional<Notification> optionalNotification = notificationRepository.findByIdempotencyKey(idempotencyKey);
        if (optionalNotification.isPresent()){
            return optionalNotification.get();
        }

        notification.setIdempotencyKey(idempotencyKey);
        notification.setStatus(NotificationStatus.PENDING);
        Notification savedNotification = notificationRepository.save(notification);

        NotificationMessage message = new NotificationMessage(savedNotification.getId());

        OutboxEvent outboxEvent = new OutboxEvent(
                "NOTIFICATION", savedNotification.getId(),
                objectMapper.writeValueAsString(message), OutboxStatus.PENDING);
        outboxRepository.save(outboxEvent);

        return savedNotification;
    }

    public Notification getById(UUID id) {
        return notificationRepository.findById(id).orElseThrow(
                () -> new RuntimeException("Notification with id " + id + " not found"));
    }
}
