package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.BpmnError;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.Modeles.ResultatPaiement;
import tn.unishop.orchestrateur.client.PartenairesApi;

import java.math.BigDecimal;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.*;

/**
 * Tâche « Débiter le paiement » — consomme POST /paiements du service Paiement.
 * La référence CMD-{commandeId} rend l'appel idempotent (rejeu sans double débit).
 * Paiement refusé → erreur BPMN PAIEMENT_REFUSE → compensation de la commande.
 */
@Component("debiterPaiementDelegate")
public class DebiterPaiementDelegate implements JavaDelegate {
    private final PartenairesApi partenaires;

    public DebiterPaiementDelegate(PartenairesApi partenaires) {
        this.partenaires = partenaires;
    }

    @Override
    public void execute(DelegateExecution execution) {
        int commandeId = Variables.entier(execution, COMMANDE_ID);
        ResultatPaiement r = partenaires.payer("CMD-" + commandeId,
                BigDecimal.valueOf(Variables.decimal(execution, MONTANT_TOTAL)),
                Variables.texte(execution, MOYEN_PAIEMENT),
                Variables.texte(execution, CLIENT_EMAIL));
        if (!r.autorise()) {
            execution.setVariable(MOTIF_REFUS, "Paiement refusé : " + r.motif());
            throw new BpmnError(ERREUR_PAIEMENT, r.motif());
        }
        execution.setVariable(TRANSACTION_ID, r.transactionId());
    }
}
