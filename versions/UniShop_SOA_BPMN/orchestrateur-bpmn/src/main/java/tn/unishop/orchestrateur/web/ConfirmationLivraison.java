package tn.unishop.orchestrateur.web;

/** Corps envoyé par le service Livraison sur l'URL de rappel. */
public record ConfirmationLivraison(Integer commandeId, String numeroSuivi, String dateLivraison) { }
