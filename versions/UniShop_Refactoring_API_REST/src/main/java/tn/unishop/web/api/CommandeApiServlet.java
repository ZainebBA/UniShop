package tn.unishop.web.api;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.config.AppContext;
import tn.unishop.dto.CommandeRequest;
import tn.unishop.dto.StatutRequest;
import tn.unishop.model.Commande;
import tn.unishop.service.CommandeService;

/**
 * Ressource REST « commandes ».
 * <pre>
 * GET   /api/commandes                     liste (filtre ?email=client@exemple.tn)
 * POST  /api/commandes                     passer une commande      → 201 | 400 | 404 | 409
 * GET   /api/commandes/{id}                détail avec lignes       → 200 | 404
 * PATCH /api/commandes/{id}                {"statut":"VALIDEE"}     → 200 | 400 | 404 | 409
 * POST  /api/commandes/{id}/annulation     annuler + restituer stock → 200 | 404 | 409
 * </pre>
 */
@WebServlet(name = "CommandeApiServlet", urlPatterns = "/api/commandes/*")
public class CommandeApiServlet extends AbstractApiServlet {
    private transient CommandeService commandeService;

    public CommandeApiServlet() { }

    public CommandeApiServlet(CommandeService commandeService) {
        this.commandeService = commandeService;
    }

    @Override
    public void init() {
        if (commandeService == null) commandeService = AppContext.from(getServletContext()).commandeService();
    }

    @Override
    protected ApiResponse get(ApiRequest r) {
        if (r.segmentCount() == 0) return ApiResponse.ok(commandeService.lister(r.query("email")));
        if (r.segmentCount() == 1) return ApiResponse.ok(commandeService.obtenir(r.idSegment(0)));
        if (estAnnulation(r)) throw nonAutorisee(r);
        throw routeInconnue(r);
    }

    @Override
    protected ApiResponse post(ApiRequest r) {
        if (r.segmentCount() == 0) {
            Commande commande = commandeService.passerCommande(r.body(CommandeRequest.class));
            return ApiResponse.created(r.urlAbsolue("/api/commandes/" + commande.getId()), commande);
        }
        if (estAnnulation(r)) return ApiResponse.ok(commandeService.annuler(r.idSegment(0)));
        if (r.segmentCount() == 1) throw nonAutorisee(r);
        throw routeInconnue(r);
    }

    @Override
    protected ApiResponse patch(ApiRequest r) {
        if (r.segmentCount() != 1) throw r.segmentCount() == 0 ? nonAutorisee(r) : routeInconnue(r);
        int id = r.idSegment(0);
        StatutRequest demande = r.body(StatutRequest.class);
        return ApiResponse.ok(commandeService.changerStatut(id, demande.statut()));
    }

    @Override
    protected String methodesAutorisees(ApiRequest r) {
        if (r.segmentCount() == 0) return "GET, HEAD, POST, OPTIONS";
        if (estAnnulation(r)) return "POST, OPTIONS";
        return "GET, HEAD, PATCH, OPTIONS";
    }

    private static boolean estAnnulation(ApiRequest r) {
        return r.segmentCount() == 2 && "annulation".equals(r.segment(1));
    }
}
