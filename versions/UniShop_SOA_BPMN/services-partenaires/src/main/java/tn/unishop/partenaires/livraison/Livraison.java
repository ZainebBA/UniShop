package tn.unishop.partenaires.livraison;

import java.time.Instant;
import java.time.LocalDate;

/** Livraison planifiée. statut : PLANIFIEE puis LIVREE. */
public record Livraison(String numeroSuivi, Integer commandeId, String client, String adresse, String transporteur,
                        String statut, LocalDate dateEstimee, String callbackUrl, String etatRappel, Instant date) {
    Livraison avec(String nouveauStatut, String nouvelEtatRappel) {
        return new Livraison(numeroSuivi, commandeId, client, adresse, transporteur, nouveauStatut, dateEstimee,
                callbackUrl, nouvelEtatRappel, Instant.now());
    }
}
