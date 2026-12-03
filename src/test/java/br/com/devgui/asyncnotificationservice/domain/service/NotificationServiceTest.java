package br.com.devgui.asyncnotificationservice.domain.service;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.outbox.OutboxEvent;
import br.com.devgui.asyncnotificationservice.infrastructure.outbox.OutboxStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void sendShouldSaveNotificationAsPendingAndCreateOutboxEvent() {
        UUID generatedId = UUID.randomUUID();
        String idempotencyKey = "req-123";
        Notification notification = new Notification("user@email.com", "Bem-vindo!", "Sua conta foi criada.");
        String expectedPayload = "{\"notificationId\":\"" + generatedId + "\"}";

        when(notificationRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", generatedId);
            return saved;
        });
        when(objectMapper.writeValueAsString(new NotificationMessage(generatedId))).thenReturn(expectedPayload);

        Notification result = notificationService.send(notification, idempotencyKey);

        assertEquals(generatedId, result.getId());
        assertEquals(NotificationStatus.PENDING, result.getStatus());
        assertEquals(idempotencyKey, result.getIdempotencyKey());

        verify(notificationRepository).save(notification);

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());

        OutboxEvent savedOutbox = outboxCaptor.getValue();
        assertEquals("NOTIFICATION", savedOutbox.getAggregateType());
        assertEquals(generatedId, savedOutbox.getAggregateId());
        assertEquals(expectedPayload, savedOutbox.getPayload());
        assertEquals(OutboxStatus.PENDING, savedOutbox.getStatus());
        assertNull(savedOutbox.getSentAt());
    }

    @Test
    void sendShouldReturnExistingNotificationWhenIdempotencyKeyAlreadyExists() {
        UUID existingId = UUID.randomUUID();
        String idempotencyKey = "req-duplicate";
        Notification existing = new Notification("user@email.com", "Bem-vindo!", "Sua conta foi criada.", NotificationStatus.PENDING);
        existing.setIdempotencyKey(idempotencyKey);
        ReflectionTestUtils.setField(existing, "id", existingId);

        Notification incoming = new Notification("user@email.com", "Bem-vindo!", "Sua conta foi criada.");

        when(notificationRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.of(existing));

        Notification result = notificationService.send(incoming, idempotencyKey);

        assertEquals(existingId, result.getId());
        assertEquals(idempotencyKey, result.getIdempotencyKey());
        verify(notificationRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void getByIdShouldReturnNotificationWhenFound() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Assunto", "Mensagem", NotificationStatus.PENDING);
        ReflectionTestUtils.setField(notification, "id", id);

        when(notificationRepository.findById(id)).thenReturn(Optional.of(notification));

        Notification result = notificationService.getById(id);

        assertEquals(id, result.getId());
        assertEquals("user@email.com", result.getRecipient());
        verify(notificationRepository).findById(id);
    }

    @Test
    void getByIdShouldThrowExceptionWhenNotFound() {
        UUID id = UUID.randomUUID();
        when(notificationRepository.findById(id)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(RuntimeException.class, () -> notificationService.getById(id));

        assertEquals("Notification with id " + id + " not found", exception.getMessage());
    }
}
