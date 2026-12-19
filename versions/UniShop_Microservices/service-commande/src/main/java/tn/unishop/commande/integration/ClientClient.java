package tn.unishop.commande.integration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Consommateur de l'API interne du service Client : POST /api/clients/identification. */
@Component
public class ClientClient {
    private final RestClient rest;

    public ClientClient(@Qualifier("clientRestClient") RestClient rest) {
        this.rest = rest;
    }

    public record Identite(String nom, String email) { }
    /** Vue minimale du client (lecteur tolérant : les autres champs de la réponse sont ignorés). */
    public record ClientInfo(Long id, String nom, String email) { }

    public ClientInfo identifier(String nom, String email) {
        try {
            return rest.post().uri("/api/clients/identification").body(new Identite(nom, email))
                    .retrieve().body(ClientInfo.class);
        } catch (RestClientException e) {
            throw ErreursDistantes.traduire("Service Client", e);
        }
    }
}
