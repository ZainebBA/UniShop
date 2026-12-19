package tn.unishop.catalogue.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.unishop.catalogue.domaine.Produit;
import tn.unishop.catalogue.service.CatalogueService;

import java.util.List;

/** API PUBLIQUE : GET /api/categories · GET /api/categories/{nom}/produits */
@RestController
@RequestMapping("/api/categories")
public class CategorieController {
    private final CatalogueService catalogue;

    public CategorieController(CatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping
    public List<String> lister() {
        return catalogue.categories();
    }

    @GetMapping("/{nom}/produits")
    public List<Produit> produits(@PathVariable String nom) {
        return catalogue.lister(null, nom);
    }
}
