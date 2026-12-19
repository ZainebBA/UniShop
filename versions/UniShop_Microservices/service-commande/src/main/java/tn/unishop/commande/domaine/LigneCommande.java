package tn.unishop.commande.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;

/**
 * Ligne de commande. Le nom et le prix du produit sont RECOPIÉS (instantané au moment de l'achat) :
 * la commande reste lisible même si le catalogue change ou est indisponible.
 */
@Entity
public class LigneCommande {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long produitId;
    @Column(nullable = false, length = 120)
    private String produitNom;
    @Column(nullable = false)
    private int quantite;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prixUnitaire;

    protected LigneCommande() { }

    public LigneCommande(Long produitId, String produitNom, int quantite, BigDecimal prixUnitaire) {
        this.produitId = produitId;
        this.produitNom = produitNom;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
    }

    public BigDecimal getSousTotal() { return prixUnitaire.multiply(BigDecimal.valueOf(quantite)); }
    public Long getProduitId() { return produitId; }
    public String getProduitNom() { return produitNom; }
    public int getQuantite() { return quantite; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
}
