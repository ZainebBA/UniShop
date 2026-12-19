package tn.unishop.catalogue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.unishop.catalogue.domaine.ProduitRepository;
import tn.unishop.catalogue.service.StockService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests du contrat REST du service Catalogue (API publique et API interne de stock) sur sa base H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@DisplayName("Service Catalogue — API REST")
class CatalogueApiTest {
    @Autowired MockMvc mvc;
    @Autowired ProduitRepository produits;
    @Autowired StockService stock;

    private static String reservation(String ref, String lignes) {
        return "{\"reference\":\"" + ref + "\",\"lignes\":[" + lignes + "]}";
    }

    private int stockDe(long id) { return produits.findById(id).orElseThrow().getStock(); }

    @Test
    @DisplayName("Catalogue public : liste triée, recherche, catégories, 404 en problem+json")
    void lecture() throws Exception {
        mvc.perform(get("/api/produits")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(6)))
           .andExpect(jsonPath("$[0].nom").value("Casque audio"));
        mvc.perform(get("/api/produits").param("q", "souris")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/categories")).andExpect(jsonPath("$[0]").value("Accessoires"));
        mvc.perform(get("/api/produits/999")).andExpect(status().isNotFound())
           .andExpect(header().string("Content-Type", "application/problem+json"))
           .andExpect(jsonPath("$.service").value("service-catalogue"));
    }

    @Test
    @DisplayName("Réservation : tout ou rien, prix figés, stock décrémenté, rejeu idempotent")
    void reservation() throws Exception {
        String corps = reservation("CMD-T-1", "{\"produitId\":2,\"quantite\":3},{\"produitId\":3,\"quantite\":1}");
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON).content(corps))
           .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ACTIVE"))
           .andExpect(jsonPath("$.montantTotal").value(218.70)).andExpect(jsonPath("$.lignes", hasSize(2)));
        assertThat(stockDe(2)).isEqualTo(37);

        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON).content(corps)).andExpect(status().isOk());
        assertThat(stockDe(2)).as("le rejeu ne réserve pas deux fois").isEqualTo(37);
    }

    @Test
    @DisplayName("Stock insuffisant → 409 détaillé et AUCUNE ligne réservée")
    void stockInsuffisant() throws Exception {
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(reservation("CMD-T-2", "{\"produitId\":2,\"quantite\":1},{\"produitId\":5,\"quantite\":50}")))
           .andExpect(status().isConflict()).andExpect(jsonPath("$.details['5']").exists());
        assertThat(stockDe(2)).isEqualTo(40);
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(reservation("CMD-T-3", "{\"produitId\":99,\"quantite\":1}"))).andExpect(status().isNotFound());
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(reservation("", "{\"produitId\":1,\"quantite\":0}")))
           .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details").exists());
    }

    @Test
    @DisplayName("Libération (compensation) : stock restitué, idempotente")
    void liberation() throws Exception {
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(reservation("CMD-T-4", "{\"produitId\":4,\"quantite\":5}"))).andExpect(status().isOk());
        assertThat(stockDe(4)).isEqualTo(13);
        mvc.perform(post("/api/stock/reservations/CMD-T-4/liberation")).andExpect(jsonPath("$.statut").value("LIBEREE"));
        mvc.perform(post("/api/stock/reservations/CMD-T-4/liberation")).andExpect(status().isOk());
        assertThat(stockDe(4)).isEqualTo(18);
        mvc.perform(post("/api/stock/reservations/INCONNUE/liberation")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Événement CommandeAnnulee : stock restitué une seule fois même si l'événement est redélivré")
    void annulationIdempotente() throws Exception {
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(reservation("CMD-T-5", "{\"produitId\":3,\"quantite\":4}"))).andExpect(status().isOk());
        stock.traiterAnnulation("evt-1", "CMD-T-5");
        stock.traiterAnnulation("evt-1", "CMD-T-5");
        assertThat(stockDe(3)).isEqualTo(25);
    }

    @Test
    @DisplayName("Un produit déjà réservé ne peut pas être supprimé (409)")
    void suppression() throws Exception {
        mvc.perform(post("/api/stock/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(reservation("CMD-T-6", "{\"produitId\":1,\"quantite\":1}"))).andExpect(status().isOk());
        mvc.perform(delete("/api/produits/1")).andExpect(status().isConflict());
        mvc.perform(delete("/api/produits/6")).andExpect(status().isNoContent());
    }
}
