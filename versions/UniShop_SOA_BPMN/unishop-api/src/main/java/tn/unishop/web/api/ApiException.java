package tn.unishop.web.api;

/** Erreur liée au protocole HTTP (route inconnue, méthode non permise, JSON illisible...). */
public class ApiException extends RuntimeException {
    private final int status;
    private final String allow;

    public ApiException(int status, String message) { this(status, message, null); }

    private ApiException(int status, String message, String allow) {
        super(message);
        this.status = status;
        this.allow = allow;
    }

    public static ApiException badRequest(String message) { return new ApiException(400, message); }
    public static ApiException notFound(String path) { return new ApiException(404, "Aucune ressource ne correspond à " + path + "."); }
    public static ApiException unsupportedMediaType() {
        return new ApiException(415, "Le corps de la requête doit être envoyé en JSON (Content-Type: application/json).");
    }
    public static ApiException methodNotAllowed(String method, String allow) {
        return new ApiException(405, "Méthode " + method + " non autorisée sur cette ressource.", allow);
    }

    public int getStatus() { return status; }
    /** Valeur de l'en-tête Allow pour une réponse 405 (sinon null). */
    public String getAllow() { return allow; }
}
