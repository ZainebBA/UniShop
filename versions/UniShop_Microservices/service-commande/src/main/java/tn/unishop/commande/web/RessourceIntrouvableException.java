package tn.unishop.commande.web;

/** Ressource inexistante → 404. */
public class RessourceIntrouvableException extends RuntimeException {
    public RessourceIntrouvableException(String message) { super(message); }
}
