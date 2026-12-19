package tn.unishop.orchestrateur.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.logging.Logger;

/**
 * Client HTTP/JSON générique (JDK HttpClient + Jackson) utilisé pour consommer
 * les services Web. Il ne connaît aucune règle métier.
 */
public class JsonHttpClient {
    private static final Logger LOG = Logger.getLogger(JsonHttpClient.class.getName());
    public static final ObjectMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final String nomService;
    private final String urlBase;
    private final Duration timeout;
    private final HttpClient http;

    public JsonHttpClient(String nomService, String urlBase, Duration timeout) {
        this.nomService = nomService;
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout).build();
    }

    public JsonNode get(String chemin) { return envoyer("GET", chemin, null); }
    public JsonNode post(String chemin, Object corps) { return envoyer("POST", chemin, corps); }
    public JsonNode patch(String chemin, Object corps) { return envoyer("PATCH", chemin, corps); }

    /** Les réponses 402 (paiement refusé) portent un corps utile : on le renvoie au lieu de lever une exception. */
    public Reponse postBrut(String chemin, Object corps) { return executer("POST", chemin, corps); }

    private JsonNode envoyer(String methode, String chemin, Object corps) {
        Reponse r = executer(methode, chemin, corps);
        if (r.status() >= 400) {
            String message = r.corps() != null && r.corps().has("message") ? r.corps().get("message").asText() : "erreur " + r.status();
            throw new ServiceException(nomService, r.status(), message);
        }
        return r.corps();
    }

    private Reponse executer(String methode, String chemin, Object corps) {
        URI uri = URI.create(urlBase + chemin);
        try {
            HttpRequest.Builder requete = HttpRequest.newBuilder(uri).timeout(timeout).header("Accept", "application/json");
            if (corps == null) {
                requete.method(methode, HttpRequest.BodyPublishers.noBody());
            } else {
                requete.header("Content-Type", "application/json")
                        .method(methode, HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(corps)));
            }
            HttpResponse<byte[]> reponse = http.send(requete.build(), HttpResponse.BodyHandlers.ofByteArray());
            LOG.info(() -> "→ " + nomService + " " + methode + " " + uri + " ← " + reponse.statusCode());
            if (reponse.statusCode() >= 500) {
                throw new ServiceIndisponibleException(nomService + " en erreur (" + reponse.statusCode() + ") sur " + methode + " " + uri);
            }
            byte[] octets = reponse.body();
            JsonNode json = octets == null || octets.length == 0 ? null : JSON.readTree(octets);
            return new Reponse(reponse.statusCode(), json);
        } catch (IOException e) {
            throw new ServiceIndisponibleException(nomService + " injoignable (" + methode + " " + uri + ") : " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceIndisponibleException("Appel à " + nomService + " interrompu.", e);
        }
    }

    /** Code HTTP + corps JSON (éventuellement null). */
    public record Reponse(int status, JsonNode corps) { }
}
