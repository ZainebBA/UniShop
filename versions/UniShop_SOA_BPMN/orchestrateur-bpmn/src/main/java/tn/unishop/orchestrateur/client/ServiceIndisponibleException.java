package tn.unishop.orchestrateur.client;

/**
 * Panne TECHNIQUE d'un service Web (injoignable, délai dépassé, erreur 5xx).
 * Elle n'est pas transformée en erreur BPMN : le moteur annule la transaction, retente
 * le job (R3/PT10S) puis crée un incident visible dans Cockpit.
 */
public class ServiceIndisponibleException extends RuntimeException {
    public ServiceIndisponibleException(String message, Throwable cause) { super(message, cause); }
    public ServiceIndisponibleException(String message) { super(message); }
}
