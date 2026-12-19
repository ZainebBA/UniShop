package tn.unishop.exception;

/** Ressource inexistante (traduite en HTTP 404). */
public class ResourceNotFoundException extends UniShopException {
    public ResourceNotFoundException(String ressource, Object id) {
        super(ressource + " introuvable (id = " + id + ").");
    }
}
