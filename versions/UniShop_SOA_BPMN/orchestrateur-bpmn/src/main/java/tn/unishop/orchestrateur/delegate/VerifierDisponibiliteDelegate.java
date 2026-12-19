package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;
import tn.unishop.orchestrateur.client.Modeles.ProduitInfo;
import tn.unishop.orchestrateur.client.UniShopApi;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.*;

/**
 * Tâche « Vérifier la disponibilité » — consomme GET /api/produits/{id} pour chaque ligne.
 * Résultat : variables disponible, montantEstime et, en cas d'échec, motifRefus.
 * Le choix du chemin est laissé à la passerelle BPMN, pas au code.
 */
@Component("verifierDisponibiliteDelegate")
public class VerifierDisponibiliteDelegate implements JavaDelegate {
    private final UniShopApi uniShop;

    public VerifierDisponibiliteDelegate(UniShopApi uniShop) {
        this.uniShop = uniShop;
    }

    @Override
    public void execute(DelegateExecution execution) {
        List<String> problemes = new ArrayList<>();
        BigDecimal montant = BigDecimal.ZERO;
        for (LigneDemandee ligne : Variables.lignes(execution, LIGNES_JSON)) {
            Optional<ProduitInfo> produit = uniShop.produit(ligne.produitId());
            if (produit.isEmpty()) {
                problemes.add("produit " + ligne.produitId() + " inexistant");
            } else if (produit.get().stock() < ligne.quantite()) {
                problemes.add("« " + produit.get().nom() + " » : " + produit.get().stock()
                        + " en stock pour " + ligne.quantite() + " demandé(s)");
            } else {
                montant = montant.add(produit.get().prix().multiply(BigDecimal.valueOf(ligne.quantite())));
            }
        }
        execution.setVariable(DISPONIBLE, problemes.isEmpty());
        execution.setVariable(MONTANT_ESTIME, montant.doubleValue());
        if (!problemes.isEmpty()) {
            execution.setVariable(MOTIF_REFUS, "Produits indisponibles : " + String.join(" ; ", problemes) + ".");
        }
    }
}
