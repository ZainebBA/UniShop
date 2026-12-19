package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.ServiceException;
import tn.unishop.orchestrateur.client.UniShopApi;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.COMMANDE_ID;
import static tn.unishop.orchestrateur.processus.ProcessusCommande.STATUT_COMMANDE;

/**
 * Gestionnaire de COMPENSATION de « Créer la commande » — POST /api/commandes/{id}/annulation.
 * UniShop restitue le stock. Un 409 (déjà annulée) est ignoré : la compensation est idempotente.
 */
@Component("annulerCommandeDelegate")
public class AnnulerCommandeDelegate implements JavaDelegate {
    private final UniShopApi uniShop;

    public AnnulerCommandeDelegate(UniShopApi uniShop) {
        this.uniShop = uniShop;
    }

    @Override
    public void execute(DelegateExecution execution) {
        try {
            uniShop.annulerCommande(Variables.entier(execution, COMMANDE_ID));
        } catch (ServiceException e) {
            if (e.status() != 409) throw e;
        }
        execution.setVariable(STATUT_COMMANDE, "ANNULEE");
    }
}
