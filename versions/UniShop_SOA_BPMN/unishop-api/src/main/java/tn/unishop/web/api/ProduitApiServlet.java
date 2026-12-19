package tn.unishop.web.api;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.config.AppContext;
import tn.unishop.dto.ProduitRequest;
import tn.unishop.model.Produit;
import tn.unishop.service.ProduitService;

/**
 * Ressource REST « produits ».
 * <pre>
 * GET    /api/produits                 liste (filtres ?q=terme ou ?categorie=nom)
 * POST   /api/produits                 création            → 201 + Location
 * GET    /api/produits/{id}            détail              → 200 | 404
 * PUT    /api/produits/{id}            remplacement        → 200 | 400 | 404
 * DELETE /api/produits/{id}            suppression         → 204 | 404 | 409
 * </pre>
 */
@WebServlet(name = "ProduitApiServlet", urlPatterns = "/api/produits/*")
public class ProduitApiServlet extends AbstractApiServlet {
    private transient ProduitService produitService;

    public ProduitApiServlet() { }

    /** Constructeur utilisé par les tests (injection directe). */
    public ProduitApiServlet(ProduitService produitService) {
        this.produitService = produitService;
    }

    @Override
    public void init() {
        if (produitService == null) produitService = AppContext.from(getServletContext()).produitService();
    }

    @Override
    protected ApiResponse get(ApiRequest r) {
        if (r.segmentCount() == 0) {
            String categorie = r.query("categorie");
            if (categorie != null) return ApiResponse.ok(produitService.listerParCategorie(categorie));
            return ApiResponse.ok(produitService.rechercher(r.query("q")));
        }
        if (r.segmentCount() == 1) return ApiResponse.ok(produitService.obtenir(r.idSegment(0)));
        throw routeInconnue(r);
    }

    @Override
    protected ApiResponse post(ApiRequest r) {
        if (r.segmentCount() != 0) throw r.segmentCount() == 1 ? nonAutorisee(r) : routeInconnue(r);
        Produit cree = produitService.creer(r.body(ProduitRequest.class));
        return ApiResponse.created(r.urlAbsolue("/api/produits/" + cree.getId()), cree);
    }

    @Override
    protected ApiResponse put(ApiRequest r) {
        if (r.segmentCount() != 1) throw r.segmentCount() == 0 ? nonAutorisee(r) : routeInconnue(r);
        int id = r.idSegment(0);
        return ApiResponse.ok(produitService.modifier(id, r.body(ProduitRequest.class)));
    }

    @Override
    protected ApiResponse delete(ApiRequest r) {
        if (r.segmentCount() != 1) throw r.segmentCount() == 0 ? nonAutorisee(r) : routeInconnue(r);
        produitService.supprimer(r.idSegment(0));
        return ApiResponse.noContent();
    }

    @Override
    protected String methodesAutorisees(ApiRequest r) {
        return r.segmentCount() == 0 ? "GET, HEAD, POST, OPTIONS" : "GET, HEAD, PUT, DELETE, OPTIONS";
    }
}
