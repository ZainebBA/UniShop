package tn.unishop.orchestrateur.web;

/** Corps de POST /api/processus/taches/{id}/decision. */
public record Decision(Boolean approuve, String commentaire) { }
