package br.com.devgui.asyncnotificationservice.domain.service;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationProducer;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationProducer notificationProducer;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void sendShouldSaveNotificationAsPendingAndPublishMessage() {
        UUID generatedId = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Bem-vindo!", "Sua conta foi criada.");

        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", generatedId);
            return saved;
        });

        Notification result = notificationService.send(notification);

        assertEquals(generatedId, result.getId());
        assertEquals(NotificationStatus.PENDING, result.getStatus());

        verify(notificationRepository).save(notification);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(notificationProducer).sendNotification(messageCaptor.capture());
        assertEquals(generatedId, messageCaptor.getValue().notificationId());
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
