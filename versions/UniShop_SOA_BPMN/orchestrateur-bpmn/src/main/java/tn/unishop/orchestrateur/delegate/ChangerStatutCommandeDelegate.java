package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.UniShopApi;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.COMMANDE_ID;
import static tn.unishop.orchestrateur.processus.ProcessusCommande.STATUT_COMMANDE;

/**
 * Tâches « Confirmer », « Marquer expédiée », « Marquer livrée » — PATCH /api/commandes/{id}.
 * Le statut cible n'est PAS codé en Java : il est lu dans le paramètre d'entrée
 * « statutCible » de chaque tâche du modèle BPMN (un même service, trois usages).
 */
@Component("changerStatutCommandeDelegate")
public class ChangerStatutCommandeDelegate implements JavaDelegate {
    public static final String STATUT_CIBLE = "statutCible";
    private final UniShopApi uniShop;

    public ChangerStatutCommandeDelegate(UniShopApi uniShop) {
        this.uniShop = uniShop;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String statut = Variables.texte(execution, STATUT_CIBLE);
        if (statut == null) throw new IllegalStateException("Paramètre d'entrée « statutCible » manquant dans le modèle.");
        uniShop.changerStatut(Variables.entier(execution, COMMANDE_ID), statut);
        execution.setVariable(STATUT_COMMANDE, statut);
    }
}
