package br.com.devgui.asyncnotificationservice.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CreateNotificationRequest(
        @Email(message = "recipient must be a valid email address")
        @NotBlank(message = "recipient is required")
        String recipient,
        @NotBlank(message = "subject is required")
        String subject,
        @NotBlank(message = "message is required")
        String message
) {
}
