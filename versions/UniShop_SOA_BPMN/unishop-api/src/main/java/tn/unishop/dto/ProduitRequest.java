package tn.unishop.dto;

import java.math.BigDecimal;

/** Données reçues pour créer ou modifier un produit (POST / PUT /api/produits). */
public record ProduitRequest(String nom, String description, BigDecimal prix, String categorie, Integer stock) { }
