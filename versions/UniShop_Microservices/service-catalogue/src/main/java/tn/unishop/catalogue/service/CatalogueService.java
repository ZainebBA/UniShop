package tn.unishop.catalogue.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.unishop.catalogue.api.ProduitRequest;
import tn.unishop.catalogue.domaine.Produit;
import tn.unishop.catalogue.domaine.ProduitRepository;
import tn.unishop.catalogue.domaine.ReservationRepository;
import tn.unishop.catalogue.web.ConflitException;
import tn.unishop.catalogue.web.RessourceIntrouvableException;

import java.util.List;

/** Consultation et administration du catalogue. */
@Service
@Transactional(readOnly = true)
public class CatalogueService {
    private final ProduitRepository produits;
    private final ReservationRepository reservations;

    public CatalogueService(ProduitRepository produits, ReservationRepository reservations) {
        this.produits = produits;
        this.reservations = reservations;
    }

    public List<Produit> lister(String terme, String categorie) {
        if (categorie != null && !categorie.isBlank()) return produits.findByCategorieIgnoreCaseOrderByNomAsc(categorie.trim());
        if (terme != null && !terme.isBlank()) return produits.rechercher(terme.trim());
        return produits.findAllByOrderByNomAsc();
    }

    public Produit obtenir(Long id) {
        return produits.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Produit " + id + " introuvable."));
    }

    public List<String> categories() {
        return produits.categories();
    }

    @Transactional
    public Produit creer(ProduitRequest r) {
        return produits.save(new Produit(r.nom(), r.description(), r.prix(), r.categorie(), r.stock()));
    }

    @Transactional
    public Produit modifier(Long id, ProduitRequest r) {
        Produit p = obtenir(id);
        p.modifier(r.nom(), r.description(), r.prix(), r.categorie(), r.stock());
        return p;
    }

    @Transactional
    public void supprimer(Long id) {
        Produit p = obtenir(id);
        if (reservations.produitReserve(id)) {
            throw new ConflitException("Le produit " + id + " figure dans des commandes : mettez plutôt son stock à 0.");
        }
        produits.delete(p);
    }
}
