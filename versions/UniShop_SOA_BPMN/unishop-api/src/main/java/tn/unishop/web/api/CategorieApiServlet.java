package tn.unishop.web.api;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.config.AppContext;
import tn.unishop.service.ProduitService;

/**
 * Ressource REST « catégories » (lecture seule).
 * <pre>
 * GET /api/categories                   liste des catégories
 * GET /api/categories/{nom}/produits    produits d'une catégorie
 * </pre>
 */
@WebServlet(name = "CategorieApiServlet", urlPatterns = "/api/categories/*")
public class CategorieApiServlet extends AbstractApiServlet {
    private transient ProduitService produitService;

    public CategorieApiServlet() { }

    public CategorieApiServlet(ProduitService produitService) {
        this.produitService = produitService;
    }

    @Override
    public void init() {
        if (produitService == null) produitService = AppContext.from(getServletContext()).produitService();
    }

    @Override
    protected ApiResponse get(ApiRequest r) {
        if (r.segmentCount() == 0) return ApiResponse.ok(produitService.listerCategories());
        if (r.segmentCount() == 2 && "produits".equals(r.segment(1))) {
            return ApiResponse.ok(produitService.listerParCategorie(r.segment(0)));
        }
        throw routeInconnue(r);
    }

    @Override
    protected String methodesAutorisees(ApiRequest r) {
        return "GET, HEAD, OPTIONS";
    }
}
