package tn.unishop.web.api;

import jakarta.servlet.annotation.WebServlet;
import tn.unishop.config.AppContext;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Point d'entrée de l'API.
 * <pre>
 * GET /api          description des ressources disponibles
 * GET /api/health   état de l'application et de la base (200 UP | 503 DOWN)
 * /api/...          toute autre route inconnue → 404 JSON
 * </pre>
 */
@WebServlet(name = "ApiIndexServlet", urlPatterns = "/api/*")
public class ApiIndexServlet extends AbstractApiServlet {
    private transient BooleanSupplier baseDisponible;

    public ApiIndexServlet() { }

    public ApiIndexServlet(BooleanSupplier baseDisponible) {
        this.baseDisponible = baseDisponible;
    }

    @Override
    public void init() {
        if (baseDisponible == null) {
            AppContext ctx = AppContext.from(getServletContext());
            baseDisponible = ctx::baseDeDonneesDisponible;
        }
    }

    @Override
    protected ApiResponse get(ApiRequest r) {
        if (r.segmentCount() == 0) return ApiResponse.ok(index());
        if (r.segmentCount() == 1 && "health".equals(r.segment(0))) {
            boolean up = baseDisponible.getAsBoolean();
            Map<String, Object> etat = new LinkedHashMap<>();
            etat.put("status", up ? "UP" : "DOWN");
            etat.put("database", up ? "UP" : "DOWN");
            etat.put("timestamp", Instant.now());
            return ApiResponse.status(up ? 200 : 503, etat);
        }
        throw routeInconnue(r);
    }

    @Override
    protected String methodesAutorisees(ApiRequest r) {
        return "GET, HEAD, OPTIONS";
    }

    private static Map<String, Object> index() {
        Map<String, Object> index = new LinkedHashMap<>();
        index.put("application", "UniShop API");
        index.put("version", "2.0.0");
        index.put("ressources", List.of(
                "GET    /api/health",
                "GET    /api/produits?q=&categorie=",
                "POST   /api/produits",
                "GET    /api/produits/{id}",
                "PUT    /api/produits/{id}",
                "DELETE /api/produits/{id}",
                "GET    /api/categories",
                "GET    /api/categories/{nom}/produits",
                "GET    /api/commandes?email=",
                "POST   /api/commandes",
                "GET    /api/commandes/{id}",
                "PATCH  /api/commandes/{id}",
                "POST   /api/commandes/{id}/annulation"));
        return index;
    }
}
