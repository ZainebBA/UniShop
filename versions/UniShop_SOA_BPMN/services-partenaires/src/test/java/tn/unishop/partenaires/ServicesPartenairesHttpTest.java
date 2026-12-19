package tn.unishop.partenaires;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tn.unishop.partenaires.http.Json;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests HTTP réels des trois services, y compris le rappel asynchrone de livraison. */
@DisplayName("Services partenaires — contrat HTTP")
class ServicesPartenairesHttpTest {
    private ServicesPartenairesApplication app;
    private HttpServer fauxOrchestrateur;
    private final BlockingQueue<String> rappelsRecus = new ArrayBlockingQueue<>(10);
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private String base;
    private String callbackUrl;

    @BeforeEach
    void demarrer() throws Exception {
        app = new ServicesPartenairesApplication(0, Duration.ofMillis(300), Duration.ofMillis(100)).demarrer();
        base = "http://localhost:" + app.port();
        // Faux orchestrateur qui reçoit la confirmation de livraison
        fauxOrchestrateur = HttpServer.create(new InetSocketAddress(0), 0);
        fauxOrchestrateur.createContext("/callback", ex -> {
            rappelsRecus.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            ex.sendResponseHeaders(204, -1);
            ex.close();
        });
        fauxOrchestrateur.start();
        callbackUrl = "http://localhost:" + fauxOrchestrateur.getAddress().getPort() + "/callback";
    }

    @AfterEach
    void arreter() {
        app.arreter();
        fauxOrchestrateur.stop(0);
    }

    @Test
    @DisplayName("POST /paiements : 201 autorisé, 402 refusé ; remboursement 200")
    void paiement() throws Exception {
        HttpResponse<String> ok = post("/paiements", "{\"reference\":\"CMD-1\",\"montant\":120.5,\"moyenPaiement\":\"CARTE_OK\",\"client\":\"a@b.tn\"}");
        assertEquals(201, ok.statusCode());
        String transaction = Json.MAPPER.readTree(ok.body()).get("transactionId").asText();
        assertEquals(402, post("/paiements", "{\"reference\":\"CMD-2\",\"montant\":10,\"moyenPaiement\":\"CARTE_REFUSEE\"}").statusCode());
        HttpResponse<String> remb = post("/paiements/" + transaction + "/remboursement", "");
        assertEquals(200, remb.statusCode());
        assertEquals("REMBOURSE", Json.MAPPER.readTree(remb.body()).get("statut").asText());
        assertEquals(400, post("/paiements", "{pas du json").statusCode());
    }

    @Test
    @DisplayName("POST /livraisons : 201 puis rappel HTTP asynchrone vers l'URL fournie")
    void livraisonAvecRappel() throws Exception {
        HttpResponse<String> r = post("/livraisons",
                "{\"commandeId\":42,\"client\":\"a@b.tn\",\"adresse\":\"Tunis\",\"callbackUrl\":\"" + callbackUrl + "\"}");
        assertEquals(201, r.statusCode());
        JsonNode livraison = Json.MAPPER.readTree(r.body());
        assertEquals("PLANIFIEE", livraison.get("statut").asText());

        String rappel = rappelsRecus.poll(5, TimeUnit.SECONDS);
        assertNotNull(rappel, "le service doit rappeler l'orchestrateur");
        JsonNode corps = Json.MAPPER.readTree(rappel);
        assertEquals(42, corps.get("commandeId").asInt());
        assertEquals(livraison.get("numeroSuivi").asText(), corps.get("numeroSuivi").asText());

        Thread.sleep(100);
        JsonNode apres = Json.MAPPER.readTree(get("/livraisons/" + livraison.get("numeroSuivi").asText()).body());
        assertEquals("LIVREE", apres.get("statut").asText());
        assertEquals("ACQUITTE", apres.get("etatRappel").asText());
    }

    @Test
    @DisplayName("POST /notifications : 202 puis visible dans GET /notifications")
    void notification() throws Exception {
        assertEquals(202, post("/notifications", "{\"destinataire\":\"a@b.tn\",\"sujet\":\"Test\",\"message\":\"Bonjour\"}").statusCode());
        assertTrue(get("/notifications").body().contains("Bonjour"));
        assertEquals(400, post("/notifications", "{\"destinataire\":\"sans-arobase\",\"message\":\"x\"}").statusCode());
    }

    @Test
    @DisplayName("Route inconnue → 404, méthode non prévue → 405")
    void erreurs() throws Exception {
        assertEquals(404, get("/paiements/a/b/c").statusCode());
        assertEquals(405, http.send(HttpRequest.newBuilder(URI.create(base + "/paiements")).DELETE().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, get("/health").statusCode());
    }

    private HttpResponse<String> post(String chemin, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + chemin)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String chemin) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + chemin)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
