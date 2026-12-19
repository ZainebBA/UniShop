package tn.unishop.commande.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Corps de POST /api/commandes (même contrat que l'API du monolithe, évaluation 2) :
 * { "client": {"nom": "...", "email": "..."}, "lignes": [ {"produitId": 1, "quantite": 2} ] }
 */
public record CommandeRequest(@NotNull @Valid Client client,
                              @NotEmpty @Size(max = 50) List<@Valid @NotNull Ligne> lignes) {

    public record Client(@NotBlank @Size(max = 120) String nom, @NotBlank @Email @Size(max = 180) String email) { }

    public record Ligne(@NotNull @Positive Long produitId, @NotNull @Min(1) @Max(1000) Integer quantite) { }
}
