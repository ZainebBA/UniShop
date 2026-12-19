package tn.unishop.catalogue.domaine;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

import java.math.BigDecimal;

/** Produit du catalogue. Les règles de stock sont portées par l'entité (modèle riche). */
@Entity
public class Produit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String nom;
    @Column(length = 2000)
    private String description;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prix;
    @Column(nullable = false, length = 80)
    private String categorie;
    @Column(nullable = false)
    private int stock;
    @Version
    @JsonIgnore
    private Long version;

    protected Produit() { }

    public Produit(String nom, String description, BigDecimal prix, String categorie, int stock) {
        appliquer(nom, description, prix, categorie, stock);
    }

    public void modifier(String nom, String description, BigDecimal prix, String categorie, int stock) {
        appliquer(nom, description, prix, categorie, stock);
    }

    private void appliquer(String nom, String description, BigDecimal prix, String categorie, int stock) {
        if (prix == null || prix.signum() < 0) throw new IllegalArgumentException("Le prix doit être positif ou nul.");
        if (stock < 0) throw new IllegalArgumentException("Le stock doit être positif ou nul.");
        this.nom = nom.trim();
        this.description = description == null ? null : description.trim();
        this.prix = prix.setScale(2, java.math.RoundingMode.HALF_UP);
        this.categorie = categorie.trim();
        this.stock = stock;
    }

    public boolean peutFournir(int quantite) { return quantite > 0 && stock >= quantite; }

    /** Retire du stock ; l'appelant a vérifié la disponibilité (sinon IllegalStateException). */
    public void retirer(int quantite) {
        if (!peutFournir(quantite)) throw new IllegalStateException("Stock insuffisant pour " + nom);
        stock -= quantite;
    }

    public void remettre(int quantite) {
        if (quantite <= 0) throw new IllegalArgumentException("Quantité invalide.");
        stock += quantite;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getDescription() { return description; }
    public BigDecimal getPrix() { return prix; }
    public String getCategorie() { return categorie; }
    public int getStock() { return stock; }
}
