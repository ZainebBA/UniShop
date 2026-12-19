package tn.unishop.repository;

import tn.unishop.model.Produit;
import java.util.List;
import java.util.Optional;

/** Contrat d'accès aux produits (indépendant de JDBC : remplaçable par une implémentation en mémoire). */
public interface ProduitRepository {
    List<Produit> findAll();
    List<Produit> search(String terme);
    List<Produit> findByCategorie(String categorie);
    List<String> findCategories();
    Optional<Produit> findById(int id);
    /** Lit le produit en posant un verrou (SELECT ... FOR UPDATE) : à appeler dans une transaction. */
    Optional<Produit> findByIdForUpdate(int id);
    Produit save(Produit produit);
    boolean update(Produit produit);
    boolean deleteById(int id);
    boolean isReferencedByCommande(int id);
    /** Décrémente le stock seulement s'il est suffisant ; renvoie false sinon. */
    boolean decrementerStock(int id, int quantite);
    void incrementerStock(int id, int quantite);
}
