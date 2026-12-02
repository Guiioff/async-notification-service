package br.com.devgui.asyncnotificationservice.api.mapper;

import br.com.devgui.asyncnotificationservice.api.dto.CreateNotificationRequest;
import br.com.devgui.asyncnotificationservice.api.dto.NotificationCompletedResponse;
import br.com.devgui.asyncnotificationservice.api.dto.NotificationResponse;
import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("api")
public class NotificationMapper {

    public Notification toEntity(CreateNotificationRequest request){
        return new Notification(request.recipient(), request.subject(), request.message());
    }

    public NotificationResponse toResponse(Notification notification){
        return new NotificationResponse(
                notification.getId(), notification.getRecipient(), notification.getSubject(),
                notification.getStatus(), notification.getCreatedAt(), notification.getUpdatedAt()
        );
    }

    public NotificationCompletedResponse toCompletedResponse(Notification notification){
        return new NotificationCompletedResponse(
                notification.getId(), notification.getRecipient(), notification.getSubject(),
                notification.getMessage(), notification.getStatus(),
                notification.getCreatedAt(), notification.getUpdatedAt()
        );
    }
}
