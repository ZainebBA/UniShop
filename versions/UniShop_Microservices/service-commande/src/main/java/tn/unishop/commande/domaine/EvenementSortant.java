package tn.unishop.commande.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;

import java.time.Instant;

/**
 * Boîte d'envoi transactionnelle (patron « Transactional Outbox »).
 * L'événement est écrit dans la MÊME transaction que la commande : si la commande est
 * enregistrée, l'événement le sera aussi, même si le bus est arrêté à cet instant.
 * Un publieur planifié l'envoie ensuite au bus (livraison « au moins une fois »).
 */
@Entity
public class EvenementSortant {
    @Id
    @Column(length = 40)
    private String id;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false, length = 80)
    private String topic;
    @Lob
    @Column(nullable = false)
    private String contenu;
    @Column(nullable = false)
    private Instant dateCreation;
    private Instant datePublication;
    @Column(nullable = false)
    private int tentatives;

    protected EvenementSortant() { }

    public EvenementSortant(String id, String type, String topic, String contenu) {
        this.id = id;
        this.type = type;
        this.topic = topic;
        this.contenu = contenu;
        this.dateCreation = Instant.now();
    }

    public void marquerPublie() {
        datePublication = Instant.now();
        tentatives++;
    }

    public void echec() { tentatives++; }

    public boolean estPublie() { return datePublication != null; }
    public String getId() { return id; }
    public String getType() { return type; }
    public String getTopic() { return topic; }
    public String getContenu() { return contenu; }
    public Instant getDateCreation() { return dateCreation; }
    public Instant getDatePublication() { return datePublication; }
    public int getTentatives() { return tentatives; }
}
