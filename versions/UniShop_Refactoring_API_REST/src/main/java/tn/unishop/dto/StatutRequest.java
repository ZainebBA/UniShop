package tn.unishop.dto;

/** Changement de statut d'une commande (PATCH /api/commandes/{id}). */
public record StatutRequest(String statut) { }
