package tn.unishop.catalogue.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Demande de réservation (API interne, appelée par le service Commande). */
public record ReservationRequest(
        @NotBlank @Size(max = 40) String reference,
        @NotEmpty @Size(max = 50) List<@Valid Ligne> lignes) {

    public record Ligne(@NotNull Long produitId, @NotNull @Min(1) Integer quantite) { }
}
