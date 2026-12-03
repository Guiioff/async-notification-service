package br.com.devgui.asyncnotificationservice.infrastructure.repository;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Transactional
    @Modifying
    @Query("UPDATE Notification n SET n.status = 'PROCESSING', n.updatedAt = CURRENT_TIMESTAMP " +
            "WHERE n.id = :id AND n.status IN ('PENDING', 'RETRYING')")
    int markAsProcessingIfEligible(@Param("id") UUID id);

    Optional<Notification> findByIdempotencyKey(String idempotencyKey);
}
