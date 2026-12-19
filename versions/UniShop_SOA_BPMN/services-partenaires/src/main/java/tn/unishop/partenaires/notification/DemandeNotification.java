package tn.unishop.partenaires.notification;

/** Corps de POST /notifications. */
public record DemandeNotification(String destinataire, String sujet, String message, String reference) { }
