package tn.unishop.dto;

/** Ligne demandée : identifiant du produit et quantité. */
public record LigneRequest(Integer produitId, Integer quantite) { }
