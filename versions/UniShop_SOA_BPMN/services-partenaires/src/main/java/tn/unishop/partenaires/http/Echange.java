package tn.unishop.partenaires.http;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;

/** Enveloppe d'un échange HTTP : segments du chemin, lecture/écriture JSON. */
public final class Echange {
    private final HttpExchange exchange;
    private final List<String> segments;

    Echange(HttpExchange exchange) {
        this.exchange = exchange;
        this.segments = Arrays.stream(exchange.getRequestURI().getPath().split("/"))
                .filter(s -> !s.isBlank()).toList();
    }

    public String methode() { return exchange.getRequestMethod(); }
    /** Segments du chemin : /paiements/PAY-1/remboursement → [paiements, PAY-1, remboursement]. */
    public List<String> segments() { return segments; }

    public <T> T corps(Class<T> type) {
        try (InputStream in = exchange.getRequestBody()) {
            byte[] octets = in.readAllBytes();
            if (octets.length == 0) throw new HttpErreur(400, "Corps de requête vide.");
            return Json.MAPPER.readValue(octets, type);
        } catch (IOException e) {
            throw new HttpErreur(400, "Corps JSON invalide.");
        }
    }

    public void repondre(int status, Object corps) throws IOException {
        byte[] json = corps == null ? new byte[0] : Json.MAPPER.writeValueAsBytes(corps);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, json.length == 0 ? -1 : json.length);
        if (json.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(json);
            }
        }
        exchange.close();
    }
}
