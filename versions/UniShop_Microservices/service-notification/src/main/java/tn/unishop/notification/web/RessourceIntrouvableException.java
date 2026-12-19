package tn.unishop.notification.web;

/** Ressource inexistante → 404. */
public class RessourceIntrouvableException extends RuntimeException {
    public RessourceIntrouvableException(String message) { super(message); }
}
