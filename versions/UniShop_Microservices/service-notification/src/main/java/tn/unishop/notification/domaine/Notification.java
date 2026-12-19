package tn.unishop.notification.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

/** Message envoyé (e-mail simulé). evenementId est unique : un événement ne produit qu'un message. */
@Entity
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 40)
    private String evenementId;
    @Column(nullable = false, length = 40)
    private String typeEvenement;
    @Column(nullable = false, length = 180)
    private String destinataire;
    @Column(nullable = false, length = 150)
    private String sujet;
    @Column(nullable = false, length = 1000)
    private String message;
    @Column(length = 40)
    private String reference;
    @Column(nullable = false)
    private Instant dateEnvoi;

    protected Notification() { }

    public Notification(String evenementId, String typeEvenement, String destinataire, String sujet, String message, String reference) {
        this.evenementId = evenementId;
        this.typeEvenement = typeEvenement;
        this.destinataire = destinataire;
        this.sujet = sujet;
        this.message = message;
        this.reference = reference;
        this.dateEnvoi = Instant.now();
    }

    public Long getId() { return id; }
    public String getEvenementId() { return evenementId; }
    public String getTypeEvenement() { return typeEvenement; }
    public String getDestinataire() { return destinataire; }
    public String getSujet() { return sujet; }
    public String getMessage() { return message; }
    public String getReference() { return reference; }
    public Instant getDateEnvoi() { return dateEnvoi; }
}
