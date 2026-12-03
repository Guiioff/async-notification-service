package br.com.devgui.asyncnotificationservice.infrastructure.outbox;

import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationMessage;
import br.com.devgui.asyncnotificationservice.infrastructure.messaging.NotificationProducer;
import br.com.devgui.asyncnotificationservice.infrastructure.repository.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Component
@Profile("relay")
public class OutboxRelay {

    private static final Logger logger = LoggerFactory.getLogger(OutboxRelay.class);

    private final Integer SEARCH_LIMIT;

    private final OutboxRepository outboxRepository;
    private final NotificationProducer notificationProducer;
    private final ObjectMapper objectMapper;

    public OutboxRelay(@Value("${relay.search-limit}") Integer searchLimit, OutboxRepository outboxRepository, NotificationProducer notificationProducer, ObjectMapper objectMapper) {
        SEARCH_LIMIT = searchLimit;
        this.outboxRepository = outboxRepository;
        this.notificationProducer = notificationProducer;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelayString = "${relay.fixed-delay-ms}")
    @Transactional
    public void extractAndPublish(){
        List<OutboxEvent> outboxEventList = outboxRepository.findPendingEventsForUpdate(
                OutboxStatus.PENDING.name(), SEARCH_LIMIT);

        for (OutboxEvent outbox : outboxEventList){
            try {
                NotificationMessage message = objectMapper.readValue(outbox.getPayload(), NotificationMessage.class);
                notificationProducer.sendNotification(message);

                outbox.markAsSent();
                outboxRepository.save(outbox);

                logger.info("Outbox event published | outboxEventId={} notificationId={}", outbox.getId(), message.notificationId());
            } catch (Exception e){
                logger.error("Failed to publish outbox event | outboxEventId={} notificationId={} reason={}", outbox.getId(), outbox.getAggregateId(), e.getMessage());
            }
        }

    }
}
