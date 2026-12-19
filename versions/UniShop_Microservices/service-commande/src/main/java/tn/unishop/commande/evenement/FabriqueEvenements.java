package tn.unishop.commande.evenement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import tn.unishop.commande.domaine.Commande;
import tn.unishop.commande.domaine.EvenementSortant;
import tn.unishop.commande.web.CorrelationFilter;

import java.time.Instant;
import java.util.UUID;

/**
 * Construit les événements publiés par le service Commande (contrat documenté dans docs/) :
 * CommandeCreee, CommandeStatutModifie, CommandeAnnulee — topic « unishop.commandes ».
 */
@Component
public class FabriqueEvenements {
    public static final String TOPIC = "unishop.commandes";
    private final ObjectMapper json;

    public FabriqueEvenements(ObjectMapper json) {
        this.json = json;
    }

    public EvenementSortant commandeCreee(Commande c) {
        return evenement("CommandeCreee", donnees(c));
    }

    public EvenementSortant commandeAnnulee(Commande c, String ancienStatut) {
        ObjectNode d = donnees(c);
        d.put("ancienStatut", ancienStatut);
        return evenement("CommandeAnnulee", d);
    }

    public EvenementSortant statutModifie(Commande c, String ancienStatut) {
        ObjectNode d = donnees(c);
        d.put("ancienStatut", ancienStatut);
        d.put("nouveauStatut", c.getStatut().name());
        return evenement("CommandeStatutModifie", d);
    }

    private ObjectNode donnees(Commande c) {
        ObjectNode d = json.createObjectNode();
        d.put("commandeId", c.getId());
        d.put("numero", c.getNumero());
        d.put("clientId", c.getClientId());
        d.put("clientNom", c.getClientNom());
        d.put("clientEmail", c.getClientEmail());
        d.put("statut", c.getStatut().name());
        d.put("montantTotal", c.getMontantTotal());
        var lignes = d.putArray("lignes");
        c.getLignes().forEach(l -> lignes.addObject()
                .put("produitId", l.getProduitId())
                .put("produitNom", l.getProduitNom())
                .put("quantite", l.getQuantite())
                .put("prixUnitaire", l.getPrixUnitaire()));
        return d;
    }

    private EvenementSortant evenement(String type, ObjectNode donnees) {
        String id = UUID.randomUUID().toString();
        EvenementMessage message = new EvenementMessage(id, type, Instant.now(), "service-commande",
                CorrelationFilter.courant(), donnees);
        try {
            return new EvenementSortant(id, type, TOPIC, json.writeValueAsString(message));
        } catch (Exception e) {
            throw new IllegalStateException("Sérialisation de l'événement impossible", e);
        }
    }
}
