package tn.unishop.commande.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Consommateur de l'API INTERNE du service Catalogue (réservation de stock).
 * Le service Commande ne connaît ni la table produit ni ses règles : seulement ce contrat.
 */
@Component
public class CatalogueClient {
    private static final Logger LOG = LoggerFactory.getLogger(CatalogueClient.class);
    private final RestClient rest;

    public CatalogueClient(@Qualifier("catalogueRestClient") RestClient rest) {
        this.rest = rest;
    }

    public record LigneDemandee(Long produitId, int quantite) { }
    public record DemandeReservation(String reference, List<LigneDemandee> lignes) { }
    public record LigneReservee(Long produitId, String produitNom, int quantite, BigDecimal prixUnitaire) { }
    public record Reservation(String reference, String statut, BigDecimal montantTotal, List<LigneReservee> lignes) { }

    /** POST /api/stock/reservations — tout ou rien ; 409 si stock insuffisant. */
    public Reservation reserver(String reference, List<LigneDemandee> lignes) {
        try {
            return rest.post().uri("/api/stock/reservations")
                    .body(new DemandeReservation(reference, lignes))
                    .retrieve().body(Reservation.class);
        } catch (RestClientException e) {
            throw ErreursDistantes.traduire("Service Catalogue", e);
        }
    }

    /**
     * POST /api/stock/reservations/{ref}/liberation — compensation. Ne lève jamais d'exception :
     * un 404 signifie qu'il n'y avait rien à libérer ; une panne est journalisée.
     */
    public boolean libererSansEchec(String reference) {
        try {
            rest.post().uri("/api/stock/reservations/{ref}/liberation", reference).retrieve().toBodilessEntity();
            LOG.info("Compensation : réservation {} libérée", reference);
            return true;
        } catch (HttpClientErrorException.NotFound e) {
            return true;
        } catch (RestClientException e) {
            LOG.error("Compensation impossible pour {} : {} — à traiter (réservation orpheline)", reference, e.getMessage());
            return false;
        }
    }
}
