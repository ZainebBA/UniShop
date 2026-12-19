package tn.unishop.web.api;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Socle commun des endpoints REST : aiguillage par méthode HTTP, sérialisation JSON,
 * traduction des erreurs. Chaque ressource n'implémente que ses handlers.
 */
public abstract class AbstractApiServlet extends HttpServlet {

    protected ApiResponse get(ApiRequest r) { throw nonAutorisee(r); }
    protected ApiResponse post(ApiRequest r) { throw nonAutorisee(r); }
    protected ApiResponse put(ApiRequest r) { throw nonAutorisee(r); }
    protected ApiResponse patch(ApiRequest r) { throw nonAutorisee(r); }
    protected ApiResponse delete(ApiRequest r) { throw nonAutorisee(r); }

    /** Méthodes autorisées pour la route demandée (en-tête Allow des réponses 405). */
    protected abstract String methodesAutorisees(ApiRequest r);

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        ApiRequest requete = new ApiRequest(req);
        ApiResponse reponse;
        try {
            reponse = switch (req.getMethod()) {
                case "GET", "HEAD" -> get(requete);
                case "POST" -> post(requete);
                case "PUT" -> put(requete);
                case "PATCH" -> patch(requete);
                case "DELETE" -> delete(requete);
                default -> throw nonAutorisee(requete);
            };
        } catch (RuntimeException e) {
            reponse = ApiExceptionMapper.toResponse(e, requete.path());
        }
        ecrire(resp, reponse, !"HEAD".equals(req.getMethod()));
    }

    protected ApiException nonAutorisee(ApiRequest r) {
        return ApiException.methodNotAllowed(r.method(), methodesAutorisees(r));
    }

    protected ApiException routeInconnue(ApiRequest r) {
        return ApiException.notFound(r.path());
    }

    private static void ecrire(HttpServletResponse resp, ApiResponse reponse, boolean avecCorps) throws IOException {
        resp.setStatus(reponse.status());
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cache-Control", "no-store");
        reponse.headers().forEach(resp::setHeader);
        if (reponse.body() == null) return;
        byte[] json = JsonMapper.get().writeValueAsBytes(reponse.body());
        resp.setContentType("application/json");
        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentLength(json.length);
        if (avecCorps) resp.getOutputStream().write(json);
    }
}
