package tn.unishop.catalogue.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.Instant;

/** Mémoire des événements déjà traités : un message reçu deux fois n'est appliqué qu'une fois (idempotence). */
@Entity
public class EvenementTraite {
    @Id
    @Column(length = 40)
    private String id;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false)
    private Instant date;

    protected EvenementTraite() { }

    public EvenementTraite(String id, String type) {
        this.id = id;
        this.type = type;
        this.date = Instant.now();
    }

    public String getId() { return id; }
}
