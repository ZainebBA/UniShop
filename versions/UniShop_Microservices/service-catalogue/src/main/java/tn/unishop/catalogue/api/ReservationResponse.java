package tn.unishop.catalogue.api;

import tn.unishop.catalogue.domaine.Reservation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Réponse de réservation : prix et noms figés que le service Commande recopie dans ses lignes. */
public record ReservationResponse(String reference, String statut, Instant dateCreation, BigDecimal montantTotal,
                                  List<Ligne> lignes) {

    public record Ligne(Long produitId, String produitNom, int quantite, BigDecimal prixUnitaire) { }

    public static ReservationResponse de(Reservation r) {
        return new ReservationResponse(r.getReference(), r.getStatut().name(), r.getDateCreation(), r.montantTotal(),
                r.getLignes().stream().map(l -> new Ligne(l.getProduitId(), l.getProduitNom(), l.getQuantite(),
                        l.getPrixUnitaire())).toList());
    }
}
