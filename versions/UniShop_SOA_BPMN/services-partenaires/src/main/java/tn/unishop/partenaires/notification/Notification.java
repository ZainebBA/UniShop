package tn.unishop.partenaires.notification;

import java.time.Instant;

/** Message envoyé à un client (e-mail simulé). */
public record Notification(String id, String destinataire, String sujet, String message, String reference, Instant date) { }
