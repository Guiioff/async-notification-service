package br.com.devgui.asyncnotificationservice.infrastructure.messaging;

import br.com.devgui.asyncnotificationservice.domain.handler.EmailNotificationHandler;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    private static final int MAX_RETRIES = 3;
    private static final int BASE_DELAY_SECONDS = 5;

    @Mock
    private EmailNotificationHandler emailNotificationHandler;

    @Mock
    private NotificationProducer notificationProducer;

    @Mock
    private Channel channel;

    private NotificationConsumer notificationConsumer;

    @BeforeEach
    void setUp() {
        notificationConsumer = new NotificationConsumer(
                MAX_RETRIES,
                BASE_DELAY_SECONDS,
                emailNotificationHandler,
                notificationProducer
        );
    }

    @Test
    void receiveNotificationShouldAckOnSuccess() throws IOException {
        NotificationMessage message = new NotificationMessage(UUID.randomUUID());
        long deliveryTag = 1L;

        notificationConsumer.receiveNotification(message, channel, deliveryTag, 0);

        verify(emailNotificationHandler).sendEmailNotification(message);
        verify(channel).basicAck(deliveryTag, false);
        verify(channel, never()).basicNack(anyLong(), eq(false), eq(false));
        verify(notificationProducer, never()).sendToRetry(eq(message), anyInt(), anyLong());
        verify(emailNotificationHandler, never()).setNotificationRetrying(message);
        verify(emailNotificationHandler, never()).setNotificationFailed(message);
    }

    @Test
    void receiveNotificationShouldScheduleRetryAndAckWhenBelowMaxRetries() throws IOException {
        NotificationMessage message = new NotificationMessage(UUID.randomUUID());
        long deliveryTag = 2L;
        int currentRetryCount = 0;

        doThrow(new RuntimeException("Simulated email sending failure"))
                .when(emailNotificationHandler).sendEmailNotification(message);

        notificationConsumer.receiveNotification(message, channel, deliveryTag, currentRetryCount);

        verify(emailNotificationHandler).setNotificationRetrying(message);

        ArgumentCaptor<Long> delayCaptor = ArgumentCaptor.forClass(Long.class);
        verify(notificationProducer).sendToRetry(eq(message), eq(currentRetryCount + 1), delayCaptor.capture());

        long delayMs = delayCaptor.getValue();
        assertTrue(delayMs >= 10_000L && delayMs <= 14_000L, "Expected delayMs between 10000 and 14000, got " + delayMs);

        verify(channel).basicAck(deliveryTag, false);
        verify(channel, never()).basicNack(anyLong(), eq(false), eq(false));
        verify(emailNotificationHandler, never()).setNotificationFailed(message);
    }

    @Test
    void receiveNotificationShouldMarkFailedAndNackToDlqWhenMaxRetriesReached() throws IOException {
        NotificationMessage message = new NotificationMessage(UUID.randomUUID());
        long deliveryTag = 3L;

        doThrow(new RuntimeException("Simulated email sending failure"))
                .when(emailNotificationHandler).sendEmailNotification(message);

        notificationConsumer.receiveNotification(message, channel, deliveryTag, MAX_RETRIES);

        verify(emailNotificationHandler).setNotificationFailed(message);
        verify(channel).basicNack(deliveryTag, false, false);
        verify(channel, never()).basicAck(anyLong(), eq(false));
        verify(notificationProducer, never()).sendToRetry(eq(message), anyInt(), anyLong());
        verify(emailNotificationHandler, never()).setNotificationRetrying(message);
    }
}
