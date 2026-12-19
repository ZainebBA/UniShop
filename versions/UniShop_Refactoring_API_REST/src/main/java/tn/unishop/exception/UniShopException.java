package tn.unishop.exception;

/**
 * Exception racine de l'application.
 * Toutes les exceptions métier sont non vérifiées (RuntimeException) afin de ne pas
 * propager de types techniques (SQLException...) à travers les couches.
 */
public abstract class UniShopException extends RuntimeException {
    protected UniShopException(String message) { super(message); }
    protected UniShopException(String message, Throwable cause) { super(message, cause); }
}
