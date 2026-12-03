package br.com.devgui.asyncnotificationservice.domain.handler;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailNotificationHandlerTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private EmailNotificationHandler emailNotificationHandler;

    @Test
    void sendEmailNotificationShouldProcessAndMarkAsCompletedWhenEligible() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Bem-vindo!", "Conta criada", NotificationStatus.PROCESSING);
        ReflectionTestUtils.setField(notification, "id", id);

        when(notificationRepository.markAsProcessingIfEligible(id)).thenReturn(1);
        when(notificationRepository.findById(id)).thenReturn(Optional.of(notification));

        emailNotificationHandler.sendEmailNotification(new NotificationMessage(id));

        assertEquals(NotificationStatus.COMPLETED, notification.getStatus());
        verify(notificationRepository).markAsProcessingIfEligible(id);
        verify(notificationRepository, times(1)).save(notification);
    }

    @Test
    void sendEmailNotificationShouldSkipWhenDuplicateOrAlreadyProcessed() {
        UUID id = UUID.randomUUID();
        when(notificationRepository.markAsProcessingIfEligible(id)).thenReturn(0);

        emailNotificationHandler.sendEmailNotification(new NotificationMessage(id));

        verify(notificationRepository).markAsProcessingIfEligible(id);
        verify(notificationRepository, never()).findById(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void sendEmailNotificationShouldThrowExceptionWhenMessageTriggersFailure() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Teste", "Deve falhar agora", NotificationStatus.PROCESSING);
        ReflectionTestUtils.setField(notification, "id", id);

        when(notificationRepository.markAsProcessingIfEligible(id)).thenReturn(1);
        when(notificationRepository.findById(id)).thenReturn(Optional.of(notification));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> emailNotificationHandler.sendEmailNotification(new NotificationMessage(id))
        );

        assertEquals("Simulated email sending failure", exception.getMessage());
        assertEquals(NotificationStatus.PROCESSING, notification.getStatus());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void sendEmailNotificationShouldThrowExceptionWhenNotificationNotFound() {
        UUID id = UUID.randomUUID();
        when(notificationRepository.markAsProcessingIfEligible(id)).thenReturn(1);
        when(notificationRepository.findById(id)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> emailNotificationHandler.sendEmailNotification(new NotificationMessage(id))
        );

        assertEquals("Notification with id " + id + " not found", exception.getMessage());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void setNotificationRetryingShouldUpdateStatusToRetrying() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Assunto", "Mensagem", NotificationStatus.PROCESSING);
        ReflectionTestUtils.setField(notification, "id", id);

        when(notificationRepository.findById(id)).thenReturn(Optional.of(notification));

        emailNotificationHandler.setNotificationRetrying(new NotificationMessage(id));

        assertEquals(NotificationStatus.RETRYING, notification.getStatus());
        verify(notificationRepository, times(1)).save(notification);
    }

    @Test
    void setNotificationFailedShouldUpdateStatusToFailed() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Assunto", "Mensagem", NotificationStatus.PROCESSING);
        ReflectionTestUtils.setField(notification, "id", id);

        when(notificationRepository.findById(id)).thenReturn(Optional.of(notification));

        emailNotificationHandler.setNotificationFailed(new NotificationMessage(id));

        assertEquals(NotificationStatus.FAILED, notification.getStatus());
        verify(notificationRepository, times(1)).save(notification);
    }

    @Test
    void setNotificationFailedShouldNotSaveWhenAlreadyFailed() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification("user@email.com", "Assunto", "Mensagem", NotificationStatus.FAILED);
        ReflectionTestUtils.setField(notification, "id", id);

        when(notificationRepository.findById(id)).thenReturn(Optional.of(notification));

        emailNotificationHandler.setNotificationFailed(new NotificationMessage(id));

        assertEquals(NotificationStatus.FAILED, notification.getStatus());
        verify(notificationRepository, never()).save(any());
    }
}
