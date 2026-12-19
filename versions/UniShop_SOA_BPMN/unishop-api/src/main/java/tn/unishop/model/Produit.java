package tn.unishop.model;

import java.math.BigDecimal;
import java.util.Objects;

/** Produit du catalogue (JavaBean : utilisé par les JSP via EL et sérialisé en JSON par l'API). */
public class Produit {
    private Integer id;
    private String nom;
    private String description;
    private BigDecimal prix;
    private String categorie;
    private int stock;

    public Produit() { }

    public Produit(Integer id, String nom, String description, BigDecimal prix, String categorie, int stock) {
        this.id = id;
        this.nom = nom;
        this.description = description;
        this.prix = prix;
        this.categorie = categorie;
        this.stock = stock;
    }

    /** Règle métier portée par l'objet : le produit peut-il servir la quantité demandée ? */
    public boolean estDisponible(int quantite) { return quantite > 0 && stock >= quantite; }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrix() { return prix; }
    public void setPrix(BigDecimal prix) { this.prix = prix; }
    public String getCategorie() { return categorie; }
    public void setCategorie(String categorie) { this.categorie = categorie; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    @Override public boolean equals(Object o) {
        return this == o || (o instanceof Produit p && id != null && id.equals(p.id));
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return "Produit{id=" + id + ", nom='" + nom + "', stock=" + stock + '}'; }
}
