package tn.unishop.passerelle;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tn.unishop.passerelle.routage.RoutesProperties;
import tn.unishop.passerelle.routage.RoutesProperties.Route;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Passerelle — table de routage")
class RoutesPropertiesTest {
    private final RoutesProperties routes = new RoutesProperties(List.of(
            new Route("service-catalogue", "http://localhost:8101", List.of("/api/produits", "/api/categories")),
            new Route("service-client", "http://localhost:8102", List.of("/api/clients")),
            new Route("service-commande", "http://localhost:8103", List.of("/api/commandes"))),
            List.of("/api/stock", "/api/clients/identification"), null, 1000);

    @Test
    @DisplayName("Chaque préfixe est routé vers son microservice propriétaire")
    void routage() {
        assertThat(routes.trouver("/api/produits").orElseThrow().service()).isEqualTo("service-catalogue");
        assertThat(routes.trouver("/api/categories/Audio/produits").orElseThrow().service()).isEqualTo("service-catalogue");
        assertThat(routes.trouver("/api/commandes/5/annulation").orElseThrow().service()).isEqualTo("service-commande");
        assertThat(routes.trouver("/api/produitsX")).isEmpty();
        assertThat(routes.trouver("/api/inconnu")).isEmpty();
    }

    @Test
    @DisplayName("Les API internes ne sont jamais exposées")
    void internes() {
        assertThat(routes.estInterne("/api/stock/reservations")).isTrue();
        assertThat(routes.estInterne("/api/clients/identification")).isTrue();
        assertThat(routes.estInterne("/api/clients/3")).isFalse();
    }
}
