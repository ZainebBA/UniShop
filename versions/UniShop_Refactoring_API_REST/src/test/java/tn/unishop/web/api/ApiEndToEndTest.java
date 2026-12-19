package tn.unishop.web.api;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tn.unishop.config.AppContext;
import tn.unishop.support.H2Database;
import tn.unishop.web.filter.CorsFilter;
import tn.unishop.web.filter.EncodingFilter;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServlet;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de bout en bout de l'API REST : un vrai Tomcat embarqué, de vraies requêtes HTTP,
 * les vraies Servlets, les vrais services et les vrais repositories JDBC (sur H2).
 * On vérifie ainsi toute la chaîne : HTTP → filtre → Servlet → service → repository → base → JSON.
 */
@DisplayName("API REST — tests de bout en bout (Tomcat embarqué + H2)")
class ApiEndToEndTest {
    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static Tomcat tomcat;
    private static H2Database base;
    private static String api;
    private static HttpClient http;

    @BeforeAll
    static void demarrerServeur() throws Exception {
        base = new H2Database();
        AppContext app = new AppContext(base);

        Path repertoire = Files.createTempDirectory("unishop-tomcat");
        tomcat = new Tomcat();
        tomcat.setBaseDir(repertoire.toString());
        tomcat.setPort(0); // port libre choisi par le système
        tomcat.getConnector();
        Context ctx = tomcat.addContext("/UniShop", repertoire.toString());

        filtre(ctx, "encoding", new EncodingFilter(), "/*");
        filtre(ctx, "cors", new CorsFilter(), "/api/*");
        servlet(ctx, "index", new ApiIndexServlet(app::baseDeDonneesDisponible), "/api/*");
        servlet(ctx, "produits", new ProduitApiServlet(app.produitService()), "/api/produits/*");
        servlet(ctx, "categories", new CategorieApiServlet(app.produitService()), "/api/categories/*");
        servlet(ctx, "commandes", new CommandeApiServlet(app.commandeService()), "/api/commandes/*");

        tomcat.start();
        api = "http://localhost:" + tomcat.getConnector().getLocalPort() + "/UniShop/api";
        http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterAll
    static void arreterServeur() throws Exception {
        tomcat.stop();
        tomcat.destroy();
    }

    @BeforeEach
    void reinitialiserBase() {
        base.reinitialiser();
    }

    // ================================================================== Santé et index

    @Test
    @DisplayName("GET /api/health → 200 UP (l'API joint bien la base)")
    void health() throws Exception {
        Reponse r = get("/health");
        assertEquals(200, r.status);
        assertEquals("UP", r.json().get("status").asText());
        assertEquals("UP", r.json().get("database").asText());
    }

    @Test
    @DisplayName("GET /api → index des ressources ; route inconnue → 404 JSON")
    void indexEtRouteInconnue() throws Exception {
        assertTrue(get("").json().get("ressources").size() >= 10);
        Reponse r = get("/inconnue");
        assertEquals(404, r.status);
        assertEquals("Not Found", r.json().get("error").asText());
    }

    // ================================================================== Produits

    @Nested
    @DisplayName("Ressource /api/produits")
    class Produits {

        @Test
        @DisplayName("GET liste → 200, JSON UTF-8, 4 produits triés, en-tête CORS")
        void liste() throws Exception {
            Reponse r = get("/produits");
            assertEquals(200, r.status);
            assertTrue(r.contentType().startsWith("application/json"));
            assertTrue(r.contentType().toLowerCase().contains("utf-8"));
            assertEquals("*", r.entete("Access-Control-Allow-Origin"));
            assertEquals(4, r.json().size());
            assertEquals("Casque audio", r.json().get(0).get("nom").asText());
            assertEquals("Ordinateur portable", r.json().get(2).get("nom").asText());
            assertEquals("Ordinateur portable pour les études et le développement.",
                    r.json().get(2).get("description").asText(), "les accents doivent être préservés");
        }

        @Test
        @DisplayName("GET ?q= et ?categorie= filtrent la liste")
        void filtres() throws Exception {
            assertEquals(1, get("/produits?q=souris").json().size());
            assertEquals(2, get("/produits?categorie=Accessoires").json().size());
            assertEquals(0, get("/produits?q=introuvable").json().size());
        }

        @Test
        @DisplayName("GET /{id} → 200 ; id inexistant → 404 ; id non numérique → 400")
        void detail() throws Exception {
            Reponse r = get("/produits/2");
            assertEquals(200, r.status);
            assertEquals("Souris sans fil", r.json().get("nom").asText());
            assertMontant("49.90", r.json().get("prix"));

            Reponse absent = get("/produits/999");
            assertEquals(404, absent.status);
            assertEquals("/UniShop/api/produits/999", absent.json().get("path").asText());
            assertEquals(400, get("/produits/abc").status);
        }

        @Test
        @DisplayName("POST → 201 + Location exploitable, accents conservés")
        void creation() throws Exception {
            Reponse r = envoyer("POST", "/produits",
                    "{\"nom\":\"Clé USB été\",\"description\":\"64 Go\",\"prix\":35.5,\"categorie\":\"Stockage\",\"stock\":30}");
            assertEquals(201, r.status);
            int id = r.json().get("id").asInt();
            String location = r.entete("Location");
            assertTrue(location.endsWith("/UniShop/api/produits/" + id), location);

            Reponse relu = brut("GET", URI.create(location), null);
            assertEquals(200, relu.status);
            assertEquals("Clé USB été", relu.json().get("nom").asText());
            assertEquals(5, get("/produits").json().size());
        }

        @Test
        @DisplayName("POST invalide → 400 avec le détail de chaque champ")
        void creationInvalide() throws Exception {
            Reponse r = envoyer("POST", "/produits", "{\"nom\":\"\",\"prix\":-5,\"categorie\":\"X\"}");
            assertEquals(400, r.status);
            JsonNode details = r.json().get("details");
            assertTrue(details.has("nom"));
            assertTrue(details.has("prix"));
        }

        @Test
        @DisplayName("POST : mauvais Content-Type → 415, JSON mal formé → 400, champ inconnu → 400")
        void erreursDeFormat() throws Exception {
            Reponse texte = brut("POST", URI.create(api + "/produits"),
                    HttpRequest.newBuilder().header("Content-Type", "text/plain")
                            .POST(HttpRequest.BodyPublishers.ofString("nom=x")));
            assertEquals(415, texte.status);
            assertEquals(400, envoyer("POST", "/produits", "{\"nom\": ").status);
            Reponse inconnu = envoyer("POST", "/produits",
                    "{\"nom\":\"A\",\"prix\":1,\"categorie\":\"B\",\"couleur\":\"rouge\"}");
            assertEquals(400, inconnu.status);
            assertTrue(inconnu.json().get("message").asText().contains("couleur"));
        }

        @Test
        @DisplayName("PUT /{id} → 200 ; produit inexistant → 404")
        void modification() throws Exception {
            String corps = "{\"nom\":\"Souris gamer\",\"description\":\"RGB\",\"prix\":79.9,\"categorie\":\"Accessoires\",\"stock\":7}";
            Reponse r = envoyer("PUT", "/produits/2", corps);
            assertEquals(200, r.status);
            assertEquals("Souris gamer", get("/produits/2").json().get("nom").asText());
            assertEquals(7, get("/produits/2").json().get("stock").asInt());
            assertEquals(404, envoyer("PUT", "/produits/999", corps).status);
        }

        @Test
        @DisplayName("DELETE → 204 puis 404 ; produit déjà commandé → 409")
        void suppression() throws Exception {
            assertEquals(204, brut("DELETE", URI.create(api + "/produits/3"), null).status);
            assertEquals(404, get("/produits/3").status);
            assertEquals(404, brut("DELETE", URI.create(api + "/produits/3"), null).status);

            assertEquals(201, envoyer("POST", "/commandes", commande("a@exemple.tn", 1, 1)).status);
            Reponse conflit = brut("DELETE", URI.create(api + "/produits/1"), null);
            assertEquals(409, conflit.status);
            assertEquals("Conflict", conflit.json().get("error").asText());
        }

        @Test
        @DisplayName("Méthode non supportée → 405 avec en-tête Allow")
        void methodeNonAutorisee() throws Exception {
            Reponse r = brut("DELETE", URI.create(api + "/produits"), null);
            assertEquals(405, r.status);
            assertTrue(r.entete("Allow").contains("POST"));
        }
    }

    // ================================================================== Catégories

    @Test
    @DisplayName("GET /api/categories et /api/categories/{nom}/produits")
    void categories() throws Exception {
        Reponse r = get("/categories");
        assertEquals(200, r.status);
        assertEquals("[\"Accessoires\",\"Audio\",\"Informatique\"]", JSON.writeValueAsString(r.json()));
        assertEquals(1, get("/categories/Audio/produits").json().size());
    }

    // ================================================================== Commandes

    @Nested
    @DisplayName("Ressource /api/commandes")
    class Commandes {

        @Test
        @DisplayName("POST multi-lignes → 201, total exact, stock décrémenté en base")
        void passerCommande() throws Exception {
            String corps = "{\"client\":{\"nom\":\"Amira\",\"email\":\"amira@exemple.tn\"},"
                    + "\"lignes\":[{\"produitId\":2,\"quantite\":3},{\"produitId\":3,\"quantite\":1}]}";
            Reponse r = envoyer("POST", "/commandes", corps);
            assertEquals(201, r.status);
            assertNotNull(r.entete("Location"));
            JsonNode c = r.json();
            assertEquals("EN_ATTENTE", c.get("statut").asText());
            assertMontant("218.70", c.get("montantTotal"));
            assertEquals(2, c.get("lignes").size());
            assertEquals("amira@exemple.tn", c.get("client").get("email").asText());
            assertNotNull(c.get("dateCommande").asText());

            assertEquals(37, get("/produits/2").json().get("stock").asInt());
            assertEquals(24, get("/produits/3").json().get("stock").asInt());
            assertEquals(200, get("/commandes/" + c.get("id").asInt()).status);
        }

        @Test
        @DisplayName("Stock insuffisant → 409 et AUCUNE modification (rollback)")
        void stockInsuffisant() throws Exception {
            String corps = "{\"client\":{\"nom\":\"Amira\",\"email\":\"amira@exemple.tn\"},"
                    + "\"lignes\":[{\"produitId\":2,\"quantite\":1},{\"produitId\":4,\"quantite\":500}]}";
            Reponse r = envoyer("POST", "/commandes", corps);
            assertEquals(409, r.status);
            assertTrue(r.json().get("message").asText().contains("Stock insuffisant"));
            assertEquals(40, base.stock(2));
            assertEquals(18, base.stock(4));
            assertEquals(0, base.compter("Commande"));
        }

        @Test
        @DisplayName("Produit inexistant → 404 ; données invalides → 400 détaillé")
        void erreurs() throws Exception {
            assertEquals(404, envoyer("POST", "/commandes", commande("a@exemple.tn", 999, 1)).status);
            Reponse invalide = envoyer("POST", "/commandes",
                    "{\"client\":{\"nom\":\"\",\"email\":\"faux\"},\"lignes\":[{\"produitId\":1,\"quantite\":0}]}");
            assertEquals(400, invalide.status);
            JsonNode d = invalide.json().get("details");
            assertTrue(d.has("client.nom") && d.has("client.email") && d.has("lignes[0].quantite"), d.toString());
            assertEquals(400, envoyer("POST", "/commandes",
                    "{\"client\":{\"nom\":\"A\",\"email\":\"a@b.tn\"},\"lignes\":[{\"produitId\":\"x\",\"quantite\":1}]}").status);
        }

        @Test
        @DisplayName("GET liste et filtre ?email=")
        void liste() throws Exception {
            envoyer("POST", "/commandes", commande("amira@exemple.tn", 1, 1));
            envoyer("POST", "/commandes", commande("youssef@exemple.tn", 2, 2));
            assertEquals(2, get("/commandes").json().size());
            Reponse filtre = get("/commandes?email=youssef@exemple.tn");
            assertEquals(1, filtre.json().size());
            assertEquals("youssef@exemple.tn", filtre.json().get(0).get("client").get("email").asText());
            assertEquals(404, get("/commandes/999").status);
        }

        @Test
        @DisplayName("PATCH statut : transition valide → 200, interdite → 409, inconnue → 400")
        void changementDeStatut() throws Exception {
            int id = envoyer("POST", "/commandes", commande("a@exemple.tn", 1, 1)).json().get("id").asInt();
            Reponse validee = envoyer("PATCH", "/commandes/" + id, "{\"statut\":\"VALIDEE\"}");
            assertEquals(200, validee.status);
            assertEquals("VALIDEE", get("/commandes/" + id).json().get("statut").asText());
            assertEquals(409, envoyer("PATCH", "/commandes/" + id, "{\"statut\":\"LIVREE\"}").status);
            assertEquals(400, envoyer("PATCH", "/commandes/" + id, "{\"statut\":\"PERDUE\"}").status);
        }

        @Test
        @DisplayName("POST /{id}/annulation → stock restitué ; deuxième annulation → 409")
        void annulation() throws Exception {
            int id = envoyer("POST", "/commandes", commande("a@exemple.tn", 4, 5)).json().get("id").asInt();
            assertEquals(13, base.stock(4));
            Reponse r = brut("POST", URI.create(api + "/commandes/" + id + "/annulation"),
                    HttpRequest.newBuilder().POST(HttpRequest.BodyPublishers.noBody()));
            assertEquals(200, r.status);
            assertEquals("ANNULEE", r.json().get("statut").asText());
            assertEquals(18, base.stock(4));
            assertEquals(409, brut("POST", URI.create(api + "/commandes/" + id + "/annulation"),
                    HttpRequest.newBuilder().POST(HttpRequest.BodyPublishers.noBody())).status);
        }
    }

    // ================================================================== CORS

    @Test
    @DisplayName("Requête de pré-vérification OPTIONS → 204 avec en-têtes CORS")
    void preflightCors() throws Exception {
        Reponse r = brut("OPTIONS", URI.create(api + "/commandes"),
                HttpRequest.newBuilder().method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"));
        assertEquals(204, r.status);
        assertTrue(r.entete("Access-Control-Allow-Methods").contains("PATCH"));
    }

    // ================================================================== utilitaires

    private static void assertMontant(String attendu, JsonNode valeur) {
        assertTrue(valeur.isNumber(), "un montant doit être un nombre JSON : " + valeur);
        assertEquals(0, new BigDecimal(attendu).compareTo(valeur.decimalValue()), "montant " + valeur);
    }

    private static String commande(String email, int produitId, int quantite) {
        return "{\"client\":{\"nom\":\"Client Test\",\"email\":\"" + email + "\"},"
                + "\"lignes\":[{\"produitId\":" + produitId + ",\"quantite\":" + quantite + "}]}";
    }

    private static Reponse get(String chemin) throws IOException, InterruptedException {
        return brut("GET", URI.create(api + chemin), null);
    }

    private static Reponse envoyer(String methode, String chemin, String json) throws IOException, InterruptedException {
        return brut(methode, URI.create(api + chemin), HttpRequest.newBuilder()
                .header("Content-Type", "application/json; charset=UTF-8")
                .method(methode, HttpRequest.BodyPublishers.ofString(json)));
    }

    private static Reponse brut(String methode, URI uri, HttpRequest.Builder builder) throws IOException, InterruptedException {
        HttpRequest.Builder b = builder == null ? HttpRequest.newBuilder().method(methode, HttpRequest.BodyPublishers.noBody()) : builder;
        HttpResponse<String> reponse = http.send(b.uri(uri).header("Accept", "application/json").build(),
                HttpResponse.BodyHandlers.ofString());
        return new Reponse(reponse);
    }

    private static void servlet(Context ctx, String nom, HttpServlet servlet, String mapping) {
        Tomcat.addServlet(ctx, nom, servlet);
        ctx.addServletMappingDecoded(mapping, nom);
    }

    private static void filtre(Context ctx, String nom, Filter filtre, String mapping) {
        FilterDef def = new FilterDef();
        def.setFilterName(nom);
        def.setFilter(filtre);
        ctx.addFilterDef(def);
        FilterMap map = new FilterMap();
        map.setFilterName(nom);
        map.addURLPattern(mapping);
        ctx.addFilterMap(map);
    }

    /** Réponse HTTP simplifiée pour les assertions. */
    private static final class Reponse {
        final int status;
        private final HttpResponse<String> brute;

        Reponse(HttpResponse<String> brute) {
            this.brute = brute;
            this.status = brute.statusCode();
        }

        JsonNode json() throws IOException { return JSON.readTree(brute.body()); }
        String entete(String nom) { return brute.headers().firstValue(nom).orElse(null); }
        String contentType() { return entete("Content-Type"); }
    }
}
