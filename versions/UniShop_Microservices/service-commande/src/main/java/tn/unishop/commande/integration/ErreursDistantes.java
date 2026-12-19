package tn.unishop.commande.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import tn.unishop.commande.web.ConflitException;
import tn.unishop.commande.web.RessourceIntrouvableException;
import tn.unishop.commande.web.ServiceIndisponibleException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Traduit les réponses d'un autre microservice (application/problem+json) en exceptions locales :
 * 404 → 404, 409 → 409 (avec les détails), autre 4xx → 400 ; panne ou 5xx → 503.
 */
final class ErreursDistantes {
    private static final ObjectMapper JSON = new ObjectMapper();

    private ErreursDistantes() { }

    static RuntimeException traduire(String service, RestClientException e) {
        if (e instanceof HttpClientErrorException h) {
            JsonNode probleme = lire(h.getResponseBodyAsString());
            String detail = probleme.path("detail").asText(service + " a refusé la demande (" + h.getStatusCode().value() + ").");
            return switch (h.getStatusCode().value()) {
                case 404 -> new RessourceIntrouvableException(detail);
                case 409 -> new ConflitException(detail, details(probleme));
                default -> new IllegalArgumentException(detail);
            };
        }
        return new ServiceIndisponibleException(service + " indisponible : " + e.getMessage(), e);
    }

    private static JsonNode lire(String corps) {
        try {
            return corps == null || corps.isBlank() ? JSON.createObjectNode() : JSON.readTree(corps);
        } catch (Exception ex) {
            return JSON.createObjectNode();
        }
    }

    private static Map<String, Object> details(JsonNode probleme) {
        Map<String, Object> d = new LinkedHashMap<>();
        probleme.path("details").fields().forEachRemaining(f -> d.put(f.getKey(), f.getValue().asText()));
        return d;
    }
}
