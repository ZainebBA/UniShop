package tn.unishop.commande.api;

import jakarta.validation.constraints.NotBlank;

/** Corps de PATCH /api/commandes/{id}. */
public record StatutRequest(@NotBlank String statut) { }
