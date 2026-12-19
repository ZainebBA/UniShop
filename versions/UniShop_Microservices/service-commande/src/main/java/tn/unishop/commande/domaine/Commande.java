package tn.unishop.commande.domaine;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Commande. Le client est référencé par son IDENTIFIANT dans le service Client (pas de clé
 * étrangère entre bases) ; nom et e-mail sont recopiés pour l'affichage et les notifications.
 */
@Entity
public class Commande {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 40)
    private String numero;
    @Column(nullable = false)
    private Long clientId;
    @Column(nullable = false, length = 120)
    private String clientNom;
    @Column(nullable = false, length = 180)
    private String clientEmail;
    @Column(nullable = false)
    private Instant dateCommande;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutCommande statut;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal montantTotal;
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "commande_id")
    private List<LigneCommande> lignes = new ArrayList<>();

    protected Commande() { }

    public Commande(String numero, Long clientId, String clientNom, String clientEmail, List<LigneCommande> lignes) {
        if (lignes == null || lignes.isEmpty()) throw new IllegalArgumentException("Une commande contient au moins une ligne.");
        this.numero = numero;
        this.clientId = clientId;
        this.clientNom = clientNom;
        this.clientEmail = clientEmail;
        this.dateCommande = Instant.now();
        this.statut = StatutCommande.EN_ATTENTE;
        this.lignes.addAll(lignes);
        this.montantTotal = lignes.stream().map(LigneCommande::getSousTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** @return l'ancien statut ; IllegalStateException si la transition est interdite. */
    public StatutCommande changerStatut(StatutCommande cible) {
        if (!statut.peutPasserA(cible)) {
            throw new IllegalStateException("Transition interdite : " + statut + " → " + cible
                    + " (possibles : " + statut.suivants() + ").");
        }
        StatutCommande ancien = statut;
        statut = cible;
        return ancien;
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public Long getClientId() { return clientId; }
    public String getClientNom() { return clientNom; }
    public String getClientEmail() { return clientEmail; }
    public Instant getDateCommande() { return dateCommande; }
    public StatutCommande getStatut() { return statut; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public List<LigneCommande> getLignes() { return lignes; }
}
