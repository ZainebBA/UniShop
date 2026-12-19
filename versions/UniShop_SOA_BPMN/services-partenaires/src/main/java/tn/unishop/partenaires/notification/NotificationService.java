package tn.unishop.partenaires.notification;

import tn.unishop.partenaires.http.HttpErreur;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

/** Simulateur d'envoi d'e-mails : les messages sont journalisés et consultables par GET. */
public class NotificationService {
    private static final Logger LOG = Logger.getLogger(NotificationService.class.getName());
    private final List<Notification> envoyees = new CopyOnWriteArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger();

    public Notification envoyer(DemandeNotification d) {
        if (d == null || d.destinataire() == null || !d.destinataire().contains("@")) {
            throw new HttpErreur(400, "Destinataire (adresse e-mail) obligatoire.");
        }
        if (d.message() == null || d.message().isBlank()) throw new HttpErreur(400, "Le message est obligatoire.");
        Notification n = new Notification("NOT-" + sequence.incrementAndGet(), d.destinataire(),
                d.sujet() == null ? "UniShop" : d.sujet(), d.message(), d.reference(), Instant.now());
        envoyees.add(n);
        LOG.info(() -> "✉ " + n.destinataire() + " | " + n.sujet() + " | " + n.message());
        return n;
    }

    public List<Notification> lister(String destinataire) {
        return destinataire == null ? List.copyOf(envoyees)
                : envoyees.stream().filter(n -> n.destinataire().equalsIgnoreCase(destinataire)).toList();
    }
}
