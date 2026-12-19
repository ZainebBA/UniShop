package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.Modeles.LivraisonInfo;
import tn.unishop.orchestrateur.client.PartenairesApi;
import tn.unishop.orchestrateur.config.OrchestrateurProperties;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.*;

/**
 * Tâche « Planifier la livraison » — POST /livraisons du service Livraison.
 * L'orchestrateur transmet son URL de rappel : la confirmation arrivera plus tard,
 * de façon asynchrone, sous forme de message BPMN « LivraisonConfirmee ».
 */
@Component("planifierLivraisonDelegate")
public class PlanifierLivraisonDelegate implements JavaDelegate {
    private final PartenairesApi partenaires;
    private final OrchestrateurProperties props;

    public PlanifierLivraisonDelegate(PartenairesApi partenaires, OrchestrateurProperties props) {
        this.partenaires = partenaires;
        this.props = props;
    }

    @Override
    public void execute(DelegateExecution execution) {
        LivraisonInfo l = partenaires.planifierLivraison(
                Variables.entier(execution, COMMANDE_ID),
                Variables.texte(execution, CLIENT_EMAIL),
                Variables.texte(execution, ADRESSE),
                props.urlRappelLivraison());
        execution.setVariable(NUMERO_SUIVI, l.numeroSuivi());
        execution.setVariable(TRANSPORTEUR, l.transporteur());
    }
}
