package tn.unishop.partenaires.paiement;

import java.math.BigDecimal;
import java.time.Instant;

/** Transaction de paiement. statut : AUTORISE, REFUSE ou REMBOURSE. */
public record Paiement(String transactionId, String reference, BigDecimal montant, String moyenPaiement,
                       String client, String statut, String motif, Instant date) {
    public Paiement avecStatut(String nouveauStatut) {
        return new Paiement(transactionId, reference, montant, moyenPaiement, client, nouveauStatut, motif, Instant.now());
    }
}
