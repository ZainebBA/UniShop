package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.BpmnError;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.Modeles.CommandeInfo;
import tn.unishop.orchestrateur.client.ServiceException;
import tn.unishop.orchestrateur.client.UniShopApi;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.*;

/**
 * Tâche « Créer la commande » — consomme POST /api/commandes (UniShop réserve le stock).
 * 409/404 (stock pris entre-temps, produit retiré) → erreur BPMN STOCK_INSUFFISANT,
 * interceptée par l'événement de bordure du modèle.
 */
@Component("creerCommandeDelegate")
public class CreerCommandeDelegate implements JavaDelegate {
    private final UniShopApi uniShop;

    public CreerCommandeDelegate(UniShopApi uniShop) {
        this.uniShop = uniShop;
    }

    @Override
    public void execute(DelegateExecution execution) {
        try {
            CommandeInfo commande = uniShop.creerCommande(
                    Variables.texte(execution, CLIENT_NOM),
                    Variables.texte(execution, CLIENT_EMAIL),
                    Variables.lignes(execution, LIGNES_JSON));
            execution.setVariable(COMMANDE_ID, commande.id());
            execution.setVariable(MONTANT_TOTAL, commande.montantTotal().doubleValue());
            execution.setVariable(STATUT_COMMANDE, commande.statut());
        } catch (ServiceException e) {
            if (e.status() == 409 || e.status() == 404) {
                execution.setVariable(MOTIF_REFUS, e.getMessage());
                throw new BpmnError(ERREUR_STOCK, e.getMessage());
            }
            throw e; // 400 : donnée incohérente → incident à analyser
        }
    }
}
