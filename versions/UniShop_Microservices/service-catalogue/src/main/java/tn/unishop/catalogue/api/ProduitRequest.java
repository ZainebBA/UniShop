package tn.unishop.catalogue.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Création / modification d'un produit. */
public record ProduitRequest(
        @NotBlank @Size(max = 120) String nom,
        @Size(max = 2000) String description,
        @NotNull @DecimalMin("0.00") BigDecimal prix,
        @NotBlank @Size(max = 80) String categorie,
        @NotNull @Min(0) Integer stock) { }
