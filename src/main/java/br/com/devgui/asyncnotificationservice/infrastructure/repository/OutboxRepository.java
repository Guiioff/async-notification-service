package br.com.devgui.asyncnotificationservice.infrastructure.repository;

import br.com.devgui.asyncnotificationservice.infrastructure.outbox.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query(value = "SELECT o.* FROM outbox_events o WHERE o.status = :status " +
            "ORDER BY o.created_at ASC LIMIT :limit FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<OutboxEvent> findPendingEventsForUpdate(@Param("status") String status,
                                         @Param("limit") Integer limit);
}
