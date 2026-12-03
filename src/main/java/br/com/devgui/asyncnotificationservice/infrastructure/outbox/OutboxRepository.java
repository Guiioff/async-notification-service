package br.com.devgui.asyncnotificationservice.infrastructure.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query("SELECT o FROM OutboxEvent o WHERE o.status = :status " +
            "ORDER BY o.createdAt ASC LIMIT :limit")
    List<OutboxEvent> findPendingEventsForUpdate(@Param("status") OutboxStatus status,
                                         @Param("limit") Integer limit);
}
