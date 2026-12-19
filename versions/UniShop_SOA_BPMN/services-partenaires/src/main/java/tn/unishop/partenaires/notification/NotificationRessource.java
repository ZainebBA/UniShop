package tn.unishop.partenaires.notification;

import tn.unishop.partenaires.http.Echange;
import tn.unishop.partenaires.http.Ressource;

import java.io.IOException;

/**
 * Service Web « Notification ».
 * <pre>
 * POST /notifications   → 202 (message accepté) | 400
 * GET  /notifications   → 200 liste des messages envoyés
 * </pre>
 */
public class NotificationRessource extends Ressource {
    private final NotificationService service;

    public NotificationRessource(NotificationService service) { this.service = service; }

    @Override
    protected void traiter(Echange e) throws IOException {
        if (e.segments().size() != 1) throw introuvable();
        switch (e.methode()) {
            case "POST" -> e.repondre(202, service.envoyer(e.corps(DemandeNotification.class)));
            case "GET" -> e.repondre(200, service.lister(null));
            default -> throw nonAutorisee();
        }
    }
}
