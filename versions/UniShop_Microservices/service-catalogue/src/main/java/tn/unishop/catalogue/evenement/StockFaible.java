package tn.unishop.catalogue.evenement;

/** Événement émis quand le stock d'un produit passe sous le seuil d'alerte. */
public record StockFaible(Long produitId, String nom, int stock, int seuil) { }
