package tn.unishop.partenaires.http;

/** Erreur à renvoyer au client avec un code HTTP précis. */
public class HttpErreur extends RuntimeException {
    private final int status;

    public HttpErreur(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() { return status; }
}
