package tn.unishop.catalogue.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.unishop.catalogue.domaine.Produit;
import tn.unishop.catalogue.service.CatalogueService;

import java.util.List;

/**
 * API PUBLIQUE (exposée par la passerelle).
 * GET /api/produits?q=&amp;categorie= · GET/PUT/DELETE /api/produits/{id} · POST /api/produits
 */
@RestController
@RequestMapping("/api/produits")
public class ProduitController {
    private final CatalogueService catalogue;

    public ProduitController(CatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping
    public List<Produit> lister(@RequestParam(required = false) String q, @RequestParam(required = false) String categorie) {
        return catalogue.lister(q, categorie);
    }

    @GetMapping("/{id}")
    public Produit obtenir(@PathVariable Long id) {
        return catalogue.obtenir(id);
    }

    @PostMapping
    public ResponseEntity<Produit> creer(@Valid @RequestBody ProduitRequest requete) {
        Produit p = catalogue.creer(requete);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(p.getId()).toUri())
                .body(p);
    }

    @PutMapping("/{id}")
    public Produit modifier(@PathVariable Long id, @Valid @RequestBody ProduitRequest requete) {
        return catalogue.modifier(id, requete);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        catalogue.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
