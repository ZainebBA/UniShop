package tn.unishop.catalogue.evenement;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.jms.TextMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.unishop.catalogue.web.CorrelationFilter;

import java.time.Instant;
import java.util.UUID;

/**
 * Publie les événements du catalogue sur le topic « unishop.catalogue », APRÈS validation de la
 * transaction. L'alerte de stock faible est informative : en cas d'indisponibilité du bus,
 * elle est journalisée et non rejouée (choix assumé, contrairement aux événements de commande
 * qui passent par une outbox).
 */
@Component
public class PublicateurEvenements {
    public static final String TOPIC = "unishop.catalogue";
    private static final Logger LOG = LoggerFactory.getLogger(PublicateurEvenements.class);

    private final JmsTemplate jms;
    private final ObjectMapper json;

    public PublicateurEvenements(JmsTemplate jms, ObjectMapper json) {
        this.jms = jms;
        this.json = json;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void stockFaible(StockFaible evenement) {
        EvenementMessage message = new EvenementMessage(UUID.randomUUID().toString(), "StockFaible", Instant.now(),
                "service-catalogue", CorrelationFilter.courant(), json.valueToTree(evenement));
        try {
            String texte = json.writeValueAsString(message);
            jms.send(TOPIC, session -> {
                TextMessage m = session.createTextMessage(texte);
                m.setStringProperty("type", message.type());
                return m;
            });
            LOG.info("Événement StockFaible publié pour le produit {}", evenement.produitId());
        } catch (Exception e) {
            LOG.warn("Événement StockFaible non publié (bus indisponible ?) : {}", e.getMessage());
        }
    }
}
