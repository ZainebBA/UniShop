package tn.unishop.partenaires.paiement;

import tn.unishop.partenaires.http.Echange;
import tn.unishop.partenaires.http.Ressource;

import java.io.IOException;
import java.util.List;

/**
 * Service Web « Paiement ».
 * <pre>
 * POST /paiements                          → 201 AUTORISE | 402 REFUSE | 400
 * GET  /paiements                          → 200 liste
 * GET  /paiements/{transactionId}          → 200 | 404
 * POST /paiements/{transactionId}/remboursement → 200 | 404 | 409
 * </pre>
 */
public class PaiementRessource extends Ressource {
    private final PaiementService service;

    public PaiementRessource(PaiementService service) { this.service = service; }

    @Override
    protected void traiter(Echange e) throws IOException {
        List<String> s = e.segments();
        String m = e.methode();
        if (s.size() == 1 && m.equals("POST")) {
            Paiement p = service.payer(e.corps(DemandePaiement.class));
            e.repondre("AUTORISE".equals(p.statut()) ? 201 : 402, p);
        } else if (s.size() == 1 && m.equals("GET")) {
            e.repondre(200, service.lister());
        } else if (s.size() == 2 && m.equals("GET")) {
            e.repondre(200, service.trouver(s.get(1)));
        } else if (s.size() == 3 && s.get(2).equals("remboursement") && m.equals("POST")) {
            e.repondre(200, service.rembourser(s.get(1)));
        } else if (s.size() <= 3) {
            throw nonAutorisee();
        } else {
            throw introuvable();
        }
    }
}
