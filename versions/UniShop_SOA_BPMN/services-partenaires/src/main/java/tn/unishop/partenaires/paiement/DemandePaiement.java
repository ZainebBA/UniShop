package tn.unishop.partenaires.paiement;

import java.math.BigDecimal;

/** Corps de POST /paiements. reference = identifiant métier côté appelant (ex. CMD-12). */
public record DemandePaiement(String reference, BigDecimal montant, String moyenPaiement, String client) { }
