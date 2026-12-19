package tn.unishop.passerelle.routage;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * GET /passerelle/sante : interroge en parallèle /actuator/health de chaque microservice et du bus.
 * Utile en démonstration pour voir quel service est arrêté.
 */
@RestController
public class SanteController {
    private final RoutesProperties routage;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();

    public SanteController(RoutesProperties routage) {
        this.routage = routage;
    }

    @GetMapping("/passerelle/sante")
    public Map<String, Object> sante() {
        Map<String, String> cibles = new LinkedHashMap<>();
        routage.routes().forEach(r -> cibles.put(r.service(), r.url()));
        if (routage.bus() != null) cibles.put("bus-evenements", routage.bus());

        Map<String, CompletableFuture<Map<String, Object>>> appels = new LinkedHashMap<>();
        cibles.forEach((nom, url) -> appels.put(nom, sonder(url)));

        Map<String, Object> services = new LinkedHashMap<>();
        appels.forEach((nom, f) -> services.put(nom, f.join()));
        boolean toutUp = services.values().stream().allMatch(v -> "UP".equals(((Map<?, ?>) v).get("statut")));

        Map<String, Object> resultat = new LinkedHashMap<>();
        resultat.put("statut", toutUp ? "UP" : "DEGRADE");
        resultat.put("date", Instant.now());
        resultat.put("services", services);
        resultat.put("routes", routage.routes().stream().map(r -> Map.of("service", r.service(), "prefixes", r.prefixes())).toList());
        resultat.put("cheminsInternesMasques", routage.cheminsInternes() == null ? List.of() : routage.cheminsInternes());
        return resultat;
    }

    private CompletableFuture<Map<String, Object>> sonder(String url) {
        long debut = System.nanoTime();
        HttpRequest requete = HttpRequest.newBuilder(URI.create(url + "/actuator/health")).timeout(Duration.ofSeconds(2)).GET().build();
        return http.sendAsync(requete, HttpResponse.BodyHandlers.ofString())
                .handle((r, e) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("url", url);
                    m.put("statut", e != null ? "DOWN" : (r.statusCode() == 200 ? "UP" : "DEGRADE (" + r.statusCode() + ")"));
                    m.put("latenceMs", (System.nanoTime() - debut) / 1_000_000);
                    return m;
                });
    }
}
