package br.com.devgui.asyncnotificationservice.api.dto;

import br.com.devgui.asyncnotificationservice.domain.model.NotificationStatus;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String recipient,
        String subject,
        NotificationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
