package tn.unishop.catalogue.domaine;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Réservation de stock demandée par le service Commande, identifiée par la RÉFÉRENCE de la
 * commande (ex. CMD-20261218-7F3A2C) : rejouer la même demande ne réserve pas deux fois.
 */
@Entity
public class Reservation {
    @Id
    @Column(length = 40)
    private String reference;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutReservation statut;
    @Column(nullable = false)
    private Instant dateCreation;
    private Instant dateLiberation;
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "reservation_reference")
    private List<LigneReservation> lignes = new ArrayList<>();

    protected Reservation() { }

    public Reservation(String reference, List<LigneReservation> lignes) {
        this.reference = reference;
        this.statut = StatutReservation.ACTIVE;
        this.dateCreation = Instant.now();
        this.lignes.addAll(lignes);
    }

    /** @return true si la réservation vient d'être libérée, false si elle l'était déjà. */
    public boolean liberer() {
        if (statut == StatutReservation.LIBEREE) return false;
        statut = StatutReservation.LIBEREE;
        dateLiberation = Instant.now();
        return true;
    }

    public BigDecimal montantTotal() {
        return lignes.stream().map(l -> l.getPrixUnitaire().multiply(BigDecimal.valueOf(l.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getReference() { return reference; }
    public StatutReservation getStatut() { return statut; }
    public Instant getDateCreation() { return dateCreation; }
    public Instant getDateLiberation() { return dateLiberation; }
    public List<LigneReservation> getLignes() { return lignes; }
}
