package tn.unishop.client.evenement;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import tn.unishop.client.service.ClientService;
import tn.unishop.client.web.CorrelationFilter;

/** Abonné aux événements CommandeCreee / CommandeAnnulee : met à jour les statistiques du client. */
@Component
public class EcouteurCommandes {
    private static final Logger LOG = LoggerFactory.getLogger(EcouteurCommandes.class);
    private final ClientService service;
    private final ObjectMapper json;

    public EcouteurCommandes(ClientService service, ObjectMapper json) {
        this.service = service;
        this.json = json;
    }

    @JmsListener(destination = "unishop.commandes", containerFactory = "abonnementDurable",
            subscription = "service-client", selector = "type IN ('CommandeCreee', 'CommandeAnnulee')")
    public void surEvenementCommande(String texte) throws Exception {
        EvenementMessage e = json.readValue(texte, EvenementMessage.class);
        MDC.put(CorrelationFilter.CLE_MDC, e.correlationId());
        try {
            LOG.info("Reçu {} ({}) pour la commande {}", e.type(), e.id(), e.donnees().get("numero").asText());
            service.appliquerEvenementCommande(e.id(), e.type(),
                    e.donnees().get("clientId").asLong(), e.donnees().get("montantTotal").decimalValue());
        } finally {
            MDC.remove(CorrelationFilter.CLE_MDC);
        }
    }
}
