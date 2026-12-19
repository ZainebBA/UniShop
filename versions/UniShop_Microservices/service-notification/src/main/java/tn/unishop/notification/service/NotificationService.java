package tn.unishop.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.unishop.notification.domaine.Notification;
import tn.unishop.notification.domaine.NotificationRepository;
import tn.unishop.notification.evenement.EvenementMessage;

import java.util.List;
import java.util.Optional;

/** Transforme un événement métier en message client. Lecteur tolérant : seuls les champs utiles sont lus. */
@Service
public class NotificationService {
    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);
    private final NotificationRepository notifications;
    private final String emailAdministrateur;

    public NotificationService(NotificationRepository notifications,
                               @Value("${notification.email-administrateur:stock@unishop.tn}") String emailAdministrateur) {
        this.notifications = notifications;
        this.emailAdministrateur = emailAdministrateur;
    }

    @Transactional
    public Optional<Notification> traiter(EvenementMessage e) {
        if (notifications.existsByEvenementId(e.id())) {
            LOG.info("Événement {} déjà notifié : ignoré", e.id());
            return Optional.empty();
        }
        Optional<Notification> n = rediger(e);
        n.ifPresent(x -> {
            notifications.save(x);
            LOG.info("✉ {} | {} | {}", x.getDestinataire(), x.getSujet(), x.getMessage());
        });
        return n;
    }

    @Transactional(readOnly = true)
    public List<Notification> lister(String destinataire) {
        return destinataire == null || destinataire.isBlank() ? notifications.findAllByOrderByIdDesc()
                : notifications.findByDestinataireIgnoreCaseOrderByIdDesc(destinataire.trim());
    }

    Optional<Notification> rediger(EvenementMessage e) {
        JsonNode d = e.donnees();
        String numero = d.path("numero").asText();
        String bonjour = "Bonjour " + d.path("clientNom").asText() + ", ";
        String email = d.path("clientEmail").asText();
        return switch (e.type()) {
            case "CommandeCreee" -> Optional.of(new Notification(e.id(), e.type(), email, "Commande " + numero + " enregistrée",
                    bonjour + "votre commande " + numero + " de " + d.path("montantTotal").asText() + " TND ("
                            + d.path("lignes").size() + " article(s)) est enregistrée.", numero));
            case "CommandeStatutModifie" -> Optional.of(new Notification(e.id(), e.type(), email,
                    "Commande " + numero + " : " + libelle(d.path("nouveauStatut").asText()),
                    bonjour + "votre commande " + numero + " est désormais " + libelle(d.path("nouveauStatut").asText()) + ".", numero));
            case "CommandeAnnulee" -> Optional.of(new Notification(e.id(), e.type(), email, "Commande " + numero + " annulée",
                    bonjour + "votre commande " + numero + " a été annulée.", numero));
            case "StockFaible" -> Optional.of(new Notification(e.id(), e.type(), emailAdministrateur,
                    "Stock faible : " + d.path("nom").asText(),
                    "Il reste " + d.path("stock").asInt() + " unité(s) de « " + d.path("nom").asText()
                            + " » (seuil " + d.path("seuil").asInt() + "). Pensez à réapprovisionner.",
                    "PRODUIT-" + d.path("produitId").asText()));
            default -> Optional.empty(); // type inconnu : ignoré (un nouveau producteur ne casse pas ce service)
        };
    }

    private static String libelle(String statut) {
        return switch (statut) {
            case "VALIDEE" -> "validée";
            case "EXPEDIEE" -> "expédiée";
            case "LIVREE" -> "livrée";
            default -> statut.toLowerCase();
        };
    }
}
