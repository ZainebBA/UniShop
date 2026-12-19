package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.PartenairesApi;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.TRANSACTION_ID;

/** Gestionnaire de COMPENSATION de « Débiter le paiement » — POST /paiements/{id}/remboursement. */
@Component("rembourserPaiementDelegate")
public class RembourserPaiementDelegate implements JavaDelegate {
    private final PartenairesApi partenaires;

    public RembourserPaiementDelegate(PartenairesApi partenaires) {
        this.partenaires = partenaires;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String transaction = Variables.texte(execution, TRANSACTION_ID);
        if (transaction != null) partenaires.rembourser(transaction); // le service est idempotent
    }
}
