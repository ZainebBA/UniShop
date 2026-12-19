package tn.unishop.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservice NOTIFICATIONS (port 8104). Purement RÉACTIF : il n'appelle aucun service et
 * n'est appelé par aucun service métier ; il s'abonne aux événements et écrit les messages clients.
 */
@SpringBootApplication
public class NotificationApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}
