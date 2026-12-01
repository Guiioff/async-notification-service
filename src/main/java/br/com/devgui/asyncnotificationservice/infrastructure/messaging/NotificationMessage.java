package br.com.devgui.asyncnotificationservice.infrastructure.messaging;

import java.util.UUID;

public record NotificationMessage(
        UUID notificationId
) {
}
