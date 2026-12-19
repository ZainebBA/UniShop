package tn.unishop.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Commande d'un client, composée d'une ou plusieurs lignes. */
public class Commande {
    private Integer id;
    private Client client;
    private LocalDateTime dateCommande;
    private StatutCommande statut = StatutCommande.EN_ATTENTE;
    private BigDecimal montantTotal = BigDecimal.ZERO;
    private List<LigneCommande> lignes = new ArrayList<>();

    /** Recalcule le total à partir des lignes (règle métier unique, plus de calcul dans la DAO). */
    public BigDecimal calculerTotal() {
        return lignes.stream().map(LigneCommande::getSousTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Client getClient() { return client; }
    public void setClient(Client client) { this.client = client; }
    public LocalDateTime getDateCommande() { return dateCommande; }
    public void setDateCommande(LocalDateTime dateCommande) { this.dateCommande = dateCommande; }
    public StatutCommande getStatut() { return statut; }
    public void setStatut(StatutCommande statut) { this.statut = statut; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public void setMontantTotal(BigDecimal montantTotal) { this.montantTotal = montantTotal; }
    public List<LigneCommande> getLignes() { return lignes; }
    public void setLignes(List<LigneCommande> lignes) { this.lignes = lignes == null ? new ArrayList<>() : new ArrayList<>(lignes); }
}
