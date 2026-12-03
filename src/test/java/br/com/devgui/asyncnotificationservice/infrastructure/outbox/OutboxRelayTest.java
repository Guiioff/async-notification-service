package br.com.devgui.asyncnotificationservice.infrastructure.outbox;

import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationProducer;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.OutboxRepository;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    private static final int SEARCH_LIMIT = 10;

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private NotificationProducer notificationProducer;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private OutboxRelay outboxRelay;

    @BeforeEach
    void setUp() {
        outboxRelay = new OutboxRelay(SEARCH_LIMIT, outboxRepository, notificationProducer, objectMapper);
    }

    @Test
    void extractAndPublishShouldPublishPendingEventsAndMarkAsSent() {
        UUID notificationId = UUID.randomUUID();
        String payload = objectMapper.writeValueAsString(new NotificationMessage(notificationId));
        OutboxEvent event = new OutboxEvent("NOTIFICATION", notificationId, payload, OutboxStatus.PENDING);
        ReflectionTestUtils.setField(event, "id", UUID.randomUUID());

        when(outboxRepository.findPendingEventsForUpdate(OutboxStatus.PENDING.name(), SEARCH_LIMIT))
                .thenReturn(List.of(event));

        outboxRelay.extractAndPublish();

        verify(notificationProducer).sendNotification(new NotificationMessage(notificationId));
        verify(outboxRepository).save(event);
        assertEquals(OutboxStatus.SENT, event.getStatus());
        assertNotNull(event.getSentAt());
    }

    @Test
    void extractAndPublishShouldKeepEventPendingWhenBrokerFails() {
        UUID notificationId = UUID.randomUUID();
        String payload = objectMapper.writeValueAsString(new NotificationMessage(notificationId));
        OutboxEvent event = new OutboxEvent("NOTIFICATION", notificationId, payload, OutboxStatus.PENDING);
        ReflectionTestUtils.setField(event, "id", UUID.randomUUID());

        when(outboxRepository.findPendingEventsForUpdate(OutboxStatus.PENDING.name(), SEARCH_LIMIT))
                .thenReturn(List.of(event));
        doThrow(new RuntimeException("RabbitMQ unavailable"))
                .when(notificationProducer).sendNotification(new NotificationMessage(notificationId));

        outboxRelay.extractAndPublish();

        verify(notificationProducer).sendNotification(new NotificationMessage(notificationId));
        verify(outboxRepository, never()).save(any());
        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertNull(event.getSentAt());
    }

    @Test
    void extractAndPublishShouldContinueBatchWhenOneEventFails() {
        UUID failingId = UUID.randomUUID();
        UUID succeedingId = UUID.randomUUID();

        OutboxEvent failingEvent = new OutboxEvent(
                "NOTIFICATION",
                failingId,
                objectMapper.writeValueAsString(new NotificationMessage(failingId)),
                OutboxStatus.PENDING
        );
        ReflectionTestUtils.setField(failingEvent, "id", UUID.randomUUID());

        OutboxEvent succeedingEvent = new OutboxEvent(
                "NOTIFICATION",
                succeedingId,
                objectMapper.writeValueAsString(new NotificationMessage(succeedingId)),
                OutboxStatus.PENDING
        );
        ReflectionTestUtils.setField(succeedingEvent, "id", UUID.randomUUID());

        when(outboxRepository.findPendingEventsForUpdate(OutboxStatus.PENDING.name(), SEARCH_LIMIT))
                .thenReturn(List.of(failingEvent, succeedingEvent));
        doThrow(new RuntimeException("Temporary broker error"))
                .when(notificationProducer).sendNotification(new NotificationMessage(failingId));

        outboxRelay.extractAndPublish();

        assertEquals(OutboxStatus.PENDING, failingEvent.getStatus());
        assertNull(failingEvent.getSentAt());
        verify(outboxRepository, never()).save(failingEvent);

        assertEquals(OutboxStatus.SENT, succeedingEvent.getStatus());
        assertNotNull(succeedingEvent.getSentAt());
        verify(outboxRepository).save(succeedingEvent);
    }

    @Test
    void extractAndPublishShouldDoNothingWhenNoPendingEvents() {
        when(outboxRepository.findPendingEventsForUpdate(OutboxStatus.PENDING.name(), SEARCH_LIMIT))
                .thenReturn(List.of());

        outboxRelay.extractAndPublish();

        verify(notificationProducer, never()).sendNotification(any());
        verify(outboxRepository, never()).save(any());
    }
}
