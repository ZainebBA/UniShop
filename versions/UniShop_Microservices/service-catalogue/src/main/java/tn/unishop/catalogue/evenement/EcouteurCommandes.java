package tn.unishop.catalogue.evenement;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import tn.unishop.catalogue.service.StockService;
import tn.unishop.catalogue.web.CorrelationFilter;

/**
 * Abonné au topic « unishop.commandes », filtré par sélecteur JMS sur le seul type qui
 * concerne le catalogue : CommandeAnnulee → restitution du stock (cohérence à terme).
 * En cas d'exception, la session JMS est annulée et le broker redélivre le message.
 */
@Component
public class EcouteurCommandes {
    private static final Logger LOG = LoggerFactory.getLogger(EcouteurCommandes.class);

    private final StockService stock;
    private final ObjectMapper json;

    public EcouteurCommandes(StockService stock, ObjectMapper json) {
        this.stock = stock;
        this.json = json;
    }

    @JmsListener(destination = "unishop.commandes", containerFactory = "abonnementDurable",
            subscription = "service-catalogue", selector = "type = 'CommandeAnnulee'")
    public void surCommandeAnnulee(String texte) throws Exception {
        EvenementMessage e = json.readValue(texte, EvenementMessage.class);
        MDC.put(CorrelationFilter.CLE_MDC, e.correlationId());
        try {
            String reference = e.donnees().get("numero").asText();
            LOG.info("Reçu {} ({}) pour la commande {}", e.type(), e.id(), reference);
            stock.traiterAnnulation(e.id(), reference);
        } finally {
            MDC.remove(CorrelationFilter.CLE_MDC);
        }
    }
}
