package br.com.devgui.asyncnotificationservice.api.controller;

import br.com.devgui.asyncnotificationservice.api.dto.CreateNotificationRequest;
import br.com.devgui.asyncnotificationservice.api.dto.NotificationCompletedResponse;
import br.com.devgui.asyncnotificationservice.api.dto.NotificationResponse;
import br.com.devgui.asyncnotificationservice.api.mapper.NotificationMapper;
import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import br.com.devgui.asyncnotificationservice.domain.service.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/api/notifications")
@Profile("api")
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationMapper notificationMapper;

    public NotificationController(NotificationService notificationService, NotificationMapper notificationMapper) {
        this.notificationService = notificationService;
        this.notificationMapper = notificationMapper;
    }

    @PostMapping
    public ResponseEntity<NotificationResponse> createNotification(
            @RequestHeader("Idempotency-Key") @NotBlank(message = "idempotency key header is required") String idempotencyKey,
            @RequestBody @Valid CreateNotificationRequest body) {
        Notification notification = notificationMapper.toEntity(body);
        Notification createdNotification = notificationService.send(notification, idempotencyKey);
        NotificationResponse response = notificationMapper.toResponse(createdNotification);
        return ResponseEntity.accepted().body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationCompletedResponse> getNotificationById(@PathVariable UUID id){
        Notification notification = notificationService.getById(id);
        NotificationCompletedResponse response = notificationMapper.toCompletedResponse(notification);
        return ResponseEntity.ok(response);
    }
}
