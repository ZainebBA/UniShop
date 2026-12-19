package tn.unishop.exception;

/** Erreur technique d'accès aux données : enveloppe une SQLException (HTTP 500). */
public class DataAccessException extends UniShopException {
    public DataAccessException(String message, Throwable cause) { super(message, cause); }
}
