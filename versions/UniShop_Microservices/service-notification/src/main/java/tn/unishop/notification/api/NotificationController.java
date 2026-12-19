package tn.unishop.notification.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.unishop.notification.domaine.Notification;
import tn.unishop.notification.service.NotificationService;

import java.util.List;

/** API PUBLIQUE (lecture seule) : GET /api/notifications[?destinataire=] */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<Notification> lister(@RequestParam(required = false) String destinataire) {
        return service.lister(destinataire);
    }
}
