package tn.unishop.commande.evenement;

import jakarta.jms.TextMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.JmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.unishop.commande.domaine.EvenementSortant;
import tn.unishop.commande.domaine.EvenementSortantRepository;

import java.util.List;

/**
 * Relais de la boîte d'envoi : toutes les secondes, envoie au bus les événements non publiés,
 * dans l'ordre. Si le bus est arrêté, les événements attendent et partent à son retour.
 * Garantie « au moins une fois » : les abonnés sont idempotents (mémoire des événements traités).
 */
@Component
public class PublieurOutbox {
    private static final Logger LOG = LoggerFactory.getLogger(PublieurOutbox.class);
    private final EvenementSortantRepository outbox;
    private final JmsTemplate jms;

    public PublieurOutbox(EvenementSortantRepository outbox, JmsTemplate jms) {
        this.outbox = outbox;
        this.jms = jms;
    }

    @Scheduled(fixedDelayString = "${commande.outbox.intervalle-ms:1000}")
    @Transactional
    public void publier() {
        List<EvenementSortant> lot = outbox.findTop50ByDatePublicationIsNullOrderByDateCreationAsc();
        for (EvenementSortant e : lot) {
            try {
                jms.send(e.getTopic(), session -> {
                    TextMessage m = session.createTextMessage(e.getContenu());
                    m.setStringProperty("type", e.getType());
                    m.setJMSCorrelationID(e.getId());
                    return m;
                });
                e.marquerPublie();
                LOG.info("Événement {} {} publié sur {}", e.getType(), e.getId(), e.getTopic());
            } catch (JmsException ex) {
                e.echec();
                LOG.warn("Bus indisponible, {} événement(s) en attente : {}", lot.size(), ex.getMessage());
                break; // on conserve l'ordre : on réessaiera au prochain passage
            }
        }
    }
}
