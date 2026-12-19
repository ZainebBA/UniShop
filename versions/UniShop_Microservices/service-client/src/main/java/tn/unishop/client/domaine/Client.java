package tn.unishop.client.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Client. Les statistiques d'achat sont une donnée PROPRE à ce service, alimentée par les
 * événements de commande (le service Client n'interroge jamais la base des commandes).
 */
@Entity
public class Client {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String nom;
    @Column(nullable = false, length = 180, unique = true)
    private String email;
    @Column(nullable = false)
    private Instant dateInscription;
    @Column(nullable = false)
    private int nombreCommandes;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal montantTotalAchats = BigDecimal.ZERO;

    protected Client() { }

    public Client(String nom, String email) {
        this.nom = nom.trim();
        this.email = email.trim().toLowerCase();
        this.dateInscription = Instant.now();
    }

    public void enregistrerAchat(BigDecimal montant) {
        nombreCommandes++;
        montantTotalAchats = montantTotalAchats.add(montant);
    }

    public void annulerAchat(BigDecimal montant) {
        nombreCommandes = Math.max(0, nombreCommandes - 1);
        montantTotalAchats = montantTotalAchats.subtract(montant).max(BigDecimal.ZERO);
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getEmail() { return email; }
    public Instant getDateInscription() { return dateInscription; }
    public int getNombreCommandes() { return nombreCommandes; }
    public BigDecimal getMontantTotalAchats() { return montantTotalAchats; }
}
