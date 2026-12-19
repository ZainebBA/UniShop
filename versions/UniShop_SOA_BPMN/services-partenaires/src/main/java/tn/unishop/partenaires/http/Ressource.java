package tn.unishop.partenaires.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Socle d'une ressource REST : aiguillage et traduction des erreurs en JSON. */
public abstract class Ressource implements HttpHandler {
    private static final Logger LOG = Logger.getLogger(Ressource.class.getName());

    protected abstract void traiter(Echange echange) throws IOException;

    @Override
    public final void handle(HttpExchange exchange) throws IOException {
        Echange echange = new Echange(exchange);
        try {
            traiter(echange);
        } catch (HttpErreur e) {
            echange.repondre(e.status(), Map.of("status", e.status(), "message", e.getMessage()));
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Erreur interne", e);
            echange.repondre(500, Map.of("status", 500, "message", "Erreur interne du service."));
        }
    }

    protected static HttpErreur introuvable() { return new HttpErreur(404, "Ressource introuvable."); }
    protected static HttpErreur nonAutorisee() { return new HttpErreur(405, "Méthode non autorisée."); }
}
