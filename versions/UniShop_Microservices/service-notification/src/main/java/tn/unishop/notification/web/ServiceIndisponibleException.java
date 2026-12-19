package tn.unishop.notification.web;

/** Un service dont on dépend ne répond pas → 503 (l'appelant peut réessayer). */
public class ServiceIndisponibleException extends RuntimeException {
    public ServiceIndisponibleException(String message, Throwable cause) { super(message, cause); }
}
