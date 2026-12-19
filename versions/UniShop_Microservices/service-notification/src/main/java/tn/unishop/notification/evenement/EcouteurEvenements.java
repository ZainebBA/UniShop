package tn.unishop.notification.evenement;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import tn.unishop.notification.service.NotificationService;
import tn.unishop.notification.web.CorrelationFilter;

/** Abonné à TOUS les événements de commande et aux alertes du catalogue. */
@Component
public class EcouteurEvenements {
    private final NotificationService service;
    private final ObjectMapper json;

    public EcouteurEvenements(NotificationService service, ObjectMapper json) {
        this.service = service;
        this.json = json;
    }

    @JmsListener(destination = "unishop.commandes", containerFactory = "abonnementDurable", subscription = "service-notification.commandes")
    public void surEvenementCommande(String texte) throws Exception {
        traiter(texte);
    }

    @JmsListener(destination = "unishop.catalogue", containerFactory = "abonnementDurable", subscription = "service-notification.catalogue")
    public void surEvenementCatalogue(String texte) throws Exception {
        traiter(texte);
    }

    private void traiter(String texte) throws Exception {
        EvenementMessage e = json.readValue(texte, EvenementMessage.class);
        MDC.put(CorrelationFilter.CLE_MDC, e.correlationId());
        try {
            service.traiter(e);
        } finally {
            MDC.remove(CorrelationFilter.CLE_MDC);
        }
    }
}
