package tn.unishop.web.api;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Enveloppe de la requête HTTP offrant des accès simples aux segments de chemin, paramètres et corps JSON. */
public final class ApiRequest {
    private final HttpServletRequest raw;
    private final List<String> segments;

    public ApiRequest(HttpServletRequest raw) {
        this.raw = raw;
        String info = raw.getPathInfo();
        this.segments = info == null ? List.of()
                : Arrays.stream(info.split("/")).filter(s -> !s.isBlank()).toList();
    }

    public String method() { return raw.getMethod(); }
    public String path() { return raw.getRequestURI(); }
    public List<String> segments() { return segments; }
    public int segmentCount() { return segments.size(); }
    public String segment(int index) { return segments.get(index); }

    /** Segment numérique (identifiant) ; 400 si ce n'est pas un entier strictement positif. */
    public int idSegment(int index) {
        String valeur = segments.get(index);
        try {
            int id = Integer.parseInt(valeur);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
            // traité ci-dessous
        }
        throw ApiException.badRequest("Identifiant invalide : « " + valeur + " ».");
    }

    public String query(String nom) {
        String v = raw.getParameter(nom);
        return v == null || v.isBlank() ? null : v.trim();
    }

    /** Lit et convertit le corps JSON ; 415 si le Content-Type n'est pas JSON, 400 si le JSON est invalide. */
    public <T> T body(Class<T> type) {
        String contentType = raw.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            throw ApiException.unsupportedMediaType();
        }
        try (InputStream in = raw.getInputStream()) {
            byte[] octets = in.readAllBytes();
            if (octets.length == 0) throw ApiException.badRequest("Le corps de la requête est vide.");
            return JsonMapper.get().readValue(octets, type);
        } catch (UnrecognizedPropertyException e) {
            throw ApiException.badRequest("Champ inconnu : « " + e.getPropertyName() + " ».");
        } catch (InvalidFormatException e) {
            throw ApiException.badRequest("Valeur invalide pour le champ « " + chemin(e) + " ».");
        } catch (JsonProcessingException e) {
            throw ApiException.badRequest("Corps JSON invalide.");
        } catch (IOException e) {
            throw ApiException.badRequest("Lecture du corps de la requête impossible.");
        }
    }

    /** URL absolue d'une ressource de l'application (en-tête Location). */
    public String urlAbsolue(String chemin) {
        StringBuilder url = new StringBuilder(raw.getScheme()).append("://").append(raw.getServerName());
        int port = raw.getServerPort();
        boolean portStandard = ("http".equals(raw.getScheme()) && port == 80) || ("https".equals(raw.getScheme()) && port == 443);
        if (!portStandard) url.append(':').append(port);
        return url.append(raw.getContextPath()).append(chemin).toString();
    }

    private static String chemin(JsonMappingException e) {
        return e.getPath().stream()
                .map(r -> r.getFieldName() != null ? r.getFieldName() : "[" + r.getIndex() + "]")
                .collect(Collectors.joining(".")).replace(".[", "[");
    }
}
