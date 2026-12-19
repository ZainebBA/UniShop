package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.PartenairesApi;

import java.util.logging.Level;
import java.util.logging.Logger;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.*;

/**
 * Toutes les tâches « Informer le client » — POST /notifications du service Notification.
 * Le type de message vient du paramètre d'entrée « typeNotification » défini dans le modèle.
 * Service NON critique : s'il est indisponible, on journalise et le processus continue
 * (dégradation maîtrisée : un e-mail perdu ne doit pas bloquer une commande).
 */
@Component("notifierClientDelegate")
public class NotifierClientDelegate implements JavaDelegate {
    private static final Logger LOG = Logger.getLogger(NotifierClientDelegate.class.getName());
    private final PartenairesApi partenaires;

    public NotifierClientDelegate(PartenairesApi partenaires) {
        this.partenaires = partenaires;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String type = Variables.texte(execution, TYPE_NOTIFICATION);
        String nom = Variables.texte(execution, CLIENT_NOM);
        Object commande = execution.getVariable(COMMANDE_ID);
        String ref = commande == null ? execution.getProcessBusinessKey() : "commande #" + commande;
        String[] contenu = contenu(type, nom, ref, execution);
        try {
            partenaires.notifier(Variables.texte(execution, CLIENT_EMAIL), contenu[0], contenu[1], ref);
            execution.setVariable("derniereNotification", type);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Notification " + type + " non envoyée (service Notification indisponible) : " + e.getMessage());
            execution.setVariable("notificationEchouee", type);
        }
    }

    static String[] contenu(String type, String nom, String ref, DelegateExecution e) {
        String bonjour = "Bonjour " + nom + ", ";
        return switch (type == null ? "" : type) {
            case "REFUS_STOCK" -> new String[] {"Commande impossible",
                    bonjour + "votre commande n'a pas pu être enregistrée. " + Variables.texte(e, MOTIF_REFUS)};
            case "REFUS_PAIEMENT" -> new String[] {"Paiement refusé",
                    bonjour + "le paiement de votre " + ref + " a été refusé ; la commande est annulée. " + Variables.texte(e, MOTIF_REFUS)};
            case "REFUS_VALIDATION" -> new String[] {"Commande annulée",
                    bonjour + "votre " + ref + " n'a pas été validée et vous a été remboursée. Motif : "
                            + Variables.texte(e, COMMENTAIRE)};
            case "EXPEDITION" -> new String[] {"Commande expédiée",
                    bonjour + "votre " + ref + " est expédiée par " + Variables.texte(e, TRANSPORTEUR)
                            + " (suivi " + Variables.texte(e, NUMERO_SUIVI) + ")."};
            case "LIVRAISON" -> new String[] {"Commande livrée", bonjour + "votre " + ref + " a été livrée. Merci de votre confiance !"};
            case "RETARD_LIVRAISON" -> new String[] {"Retard de livraison",
                    bonjour + "la livraison de votre " + ref + " (suivi " + Variables.texte(e, NUMERO_SUIVI)
                            + ") prend du retard ; notre service client vous recontacte."};
            default -> new String[] {"UniShop", bonjour + "votre " + ref + " a été mise à jour."};
        };
    }
}
