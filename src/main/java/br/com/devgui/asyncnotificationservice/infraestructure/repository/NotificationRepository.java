package br.com.devgui.asyncnotificationservice.infraestructure.repository;

import br.com.devgui.asyncnotificationservice.domain.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
}
