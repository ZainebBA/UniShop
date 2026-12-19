package tn.unishop.service;

import tn.unishop.dto.ProduitRequest;
import tn.unishop.exception.BusinessRuleException;
import tn.unishop.exception.ResourceNotFoundException;
import tn.unishop.model.Produit;
import tn.unishop.repository.ProduitRepository;
import tn.unishop.repository.TransactionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Cas d'utilisation liés au catalogue. Utilisé à la fois par les Servlets JSP et par l'API REST :
 * une seule implémentation des règles, deux présentations.
 */
public class ProduitService {
    static final int NOM_MAX = 120;
    static final int CATEGORIE_MAX = 80;
    static final int DESCRIPTION_MAX = 2000;

    private final ProduitRepository produits;
    private final TransactionManager transactions;

    public ProduitService(ProduitRepository produits, TransactionManager transactions) {
        this.produits = produits;
        this.transactions = transactions;
    }

    public List<Produit> lister() {
        return produits.findAll();
    }

    /** Recherche par nom ou catégorie ; un terme vide renvoie tout le catalogue. */
    public List<Produit> rechercher(String terme) {
        return (terme == null || terme.isBlank()) ? produits.findAll() : produits.search(terme.trim());
    }

    public List<Produit> listerParCategorie(String categorie) {
        return produits.findByCategorie(categorie.trim());
    }

    public List<String> listerCategories() {
        return produits.findCategories();
    }

    public Produit obtenir(int id) {
        return produits.findById(id).orElseThrow(() -> new ResourceNotFoundException("Produit", id));
    }

    public Produit creer(ProduitRequest requete) {
        Produit produit = valider(requete);
        return produits.save(produit);
    }

    public Produit modifier(int id, ProduitRequest requete) {
        Produit produit = valider(requete);
        produit.setId(id);
        if (!produits.update(produit)) throw new ResourceNotFoundException("Produit", id);
        return produit;
    }

    public void supprimer(int id) {
        transactions.runInTransaction(() -> {
            obtenir(id);
            if (produits.isReferencedByCommande(id)) {
                throw new BusinessRuleException("Le produit " + id
                        + " figure dans des commandes : il ne peut pas être supprimé (mettez son stock à 0).");
            }
            produits.deleteById(id);
        });
    }

    private Produit valider(ProduitRequest r) {
        Validation v = new Validation();
        if (r == null) {
            v.verifier(false, "body", "Le corps de la requête est obligatoire.");
            v.lancerSiErreurs();
        }
        v.requis("nom", r.nom(), NOM_MAX)
         .requis("categorie", r.categorie(), CATEGORIE_MAX)
         .verifier(r.description() == null || r.description().length() <= DESCRIPTION_MAX,
                 "description", "La description ne doit pas dépasser " + DESCRIPTION_MAX + " caractères.")
         .verifier(r.prix() != null, "prix", "Le prix est obligatoire.")
         .verifier(r.prix() == null || r.prix().compareTo(BigDecimal.ZERO) >= 0, "prix", "Le prix doit être positif ou nul.")
         .verifier(r.prix() == null || r.prix().compareTo(new BigDecimal("99999999.99")) <= 0, "prix", "Le prix est trop élevé.")
         .verifier(r.stock() == null || r.stock() >= 0, "stock", "Le stock doit être positif ou nul.");
        v.lancerSiErreurs();
        // Prix normalisé à 2 décimales, comme la colonne DECIMAL(10,2)
        return new Produit(null, Validation.nettoyer(r.nom()), Validation.nettoyer(r.description()),
                r.prix().setScale(2, RoundingMode.HALF_UP), Validation.nettoyer(r.categorie()), r.stock() == null ? 0 : r.stock());
    }
}
