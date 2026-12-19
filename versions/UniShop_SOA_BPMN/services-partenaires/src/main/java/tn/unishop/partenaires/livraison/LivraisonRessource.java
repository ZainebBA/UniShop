package tn.unishop.partenaires.livraison;

import tn.unishop.partenaires.http.Echange;
import tn.unishop.partenaires.http.Ressource;

import java.io.IOException;
import java.util.List;

/**
 * Service Web « Livraison ».
 * <pre>
 * POST /livraisons                         → 201 (livraison planifiée) | 400
 * GET  /livraisons                         → 200 liste
 * GET  /livraisons/{numeroSuivi}           → 200 | 404
 * POST /livraisons/{numeroSuivi}/confirmation → 200 (confirmation manuelle immédiate)
 * </pre>
 */
public class LivraisonRessource extends Ressource {
    private final LivraisonService service;

    public LivraisonRessource(LivraisonService service) { this.service = service; }

    @Override
    protected void traiter(Echange e) throws IOException {
        List<String> s = e.segments();
        String m = e.methode();
        if (s.size() == 1 && m.equals("POST")) {
            e.repondre(201, service.planifier(e.corps(DemandeLivraison.class)));
        } else if (s.size() == 1 && m.equals("GET")) {
            e.repondre(200, service.lister());
        } else if (s.size() == 2 && m.equals("GET")) {
            e.repondre(200, service.trouver(s.get(1)));
        } else if (s.size() == 3 && s.get(2).equals("confirmation") && m.equals("POST")) {
            e.repondre(200, service.confirmer(s.get(1)));
        } else if (s.size() <= 3) {
            throw nonAutorisee();
        } else {
            throw introuvable();
        }
    }
}
