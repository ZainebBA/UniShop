package tn.unishop.model;

/** Client ayant passé au moins une commande. */
public class Client {
    private Integer id;
    private String nom;
    private String email;

    public Client() { }

    public Client(Integer id, String nom, String email) {
        this.id = id;
        this.nom = nom;
        this.email = email;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
