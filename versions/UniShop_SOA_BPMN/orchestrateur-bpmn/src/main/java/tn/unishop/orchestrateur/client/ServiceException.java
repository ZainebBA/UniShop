package tn.unishop.orchestrateur.client;

/**
 * Réponse d'erreur FONCTIONNELLE d'un service Web (code HTTP 4xx) : le service a répondu,
 * mais refuse la demande. Les délégués la traduisent, si besoin, en erreur BPMN.
 */
public class ServiceException extends RuntimeException {
    private final String service;
    private final int status;

    public ServiceException(String service, int status, String message) {
        super(service + " a répondu " + status + " : " + message);
        this.service = service;
        this.status = status;
    }

    public String service() { return service; }
    public int status() { return status; }
}
