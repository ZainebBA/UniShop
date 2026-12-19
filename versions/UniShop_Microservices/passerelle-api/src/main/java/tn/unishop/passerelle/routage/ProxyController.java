package tn.unishop.passerelle.routage;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.unishop.passerelle.web.CorrelationFilter;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.Set;

/**
 * Relais HTTP générique : toute requête /api/** est transmise au microservice propriétaire
 * du préfixe, puis la réponse est renvoyée telle quelle (statut, en-têtes utiles, corps).
 */
@RestController
public class ProxyController {
    private static final Logger LOG = LoggerFactory.getLogger(ProxyController.class);
    /** En-têtes « saut par saut », interdits par le client HTTP du JDK, ou gérés ici : jamais recopiés. */
    private static final Set<String> NON_TRANSMIS = Set.of("host", "connection", "content-length", "transfer-encoding",
            "keep-alive", "upgrade", "expect", "te", "trailer", "proxy-authorization", "proxy-authenticate",
            "date", "from", "via", "warning", "accept-encoding",
            "x-correlation-id", "origin", "referer", "access-control-request-method", "access-control-request-headers");

    private final RoutesProperties routage;
    private final HttpClient http;

    public ProxyController(RoutesProperties routage) {
        this.routage = routage;
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @RequestMapping("/api/**")
    public void relayer(HttpServletRequest requete, HttpServletResponse reponse) throws IOException {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        if (routage.estInterne(chemin)) {
            erreur(reponse, 404, "route-inconnue", "Aucune ressource publique ne correspond à " + chemin + ".", null);
            return;
        }
        var route = routage.trouver(chemin);
        if (route.isEmpty()) {
            erreur(reponse, 404, "route-inconnue", "Aucun microservice ne gère " + chemin + ".", null);
            return;
        }
        String cible = route.get().url() + chemin + (requete.getQueryString() == null ? "" : "?" + requete.getQueryString());
        byte[] corps = requete.getInputStream().readAllBytes();

        HttpRequest.Builder transfert = HttpRequest.newBuilder(URI.create(cible))
                .timeout(Duration.ofMillis(routage.delaiMs() > 0 ? routage.delaiMs() : 10000))
                .method(requete.getMethod(), corps.length == 0 ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(corps));
        for (String nom : Collections.list(requete.getHeaderNames())) {
            if (NON_TRANSMIS.contains(nom.toLowerCase())) continue;
            for (String valeur : Collections.list(requete.getHeaders(nom))) transfert.header(nom, valeur);
        }
        transfert.header(CorrelationFilter.ENTETE, CorrelationFilter.courant());
        transfert.header("X-Forwarded-Host", requete.getServerName() + ":" + requete.getServerPort());
        transfert.header("X-Forwarded-Proto", requete.getScheme());
        transfert.header("X-Forwarded-For", requete.getRemoteAddr());

        long debut = System.nanoTime();
        try {
            HttpResponse<byte[]> r = http.send(transfert.build(), HttpResponse.BodyHandlers.ofByteArray());
            LOG.info("{} {} → {} {} ({} ms)", requete.getMethod(), chemin, route.get().service(), r.statusCode(),
                    (System.nanoTime() - debut) / 1_000_000);
            reponse.setStatus(r.statusCode());
            r.headers().firstValue("content-type").ifPresent(reponse::setContentType);
            r.headers().firstValue("location").ifPresent(l ->
                    reponse.setHeader("Location", l.replace(route.get().url(), baseExterne(requete))));
            reponse.setHeader("X-Servi-Par", route.get().service());
            reponse.getOutputStream().write(r.body());
        } catch (HttpConnectTimeoutException | ConnectException e) {
            erreur(reponse, 503, "service-indisponible", "Le microservice " + route.get().service() + " est indisponible.",
                    route.get().service());
        } catch (HttpTimeoutException e) {
            erreur(reponse, 504, "delai-depasse", "Le microservice " + route.get().service() + " n'a pas répondu à temps.",
                    route.get().service());
        } catch (IOException e) {
            erreur(reponse, 503, "service-indisponible", "Le microservice " + route.get().service() + " est injoignable.",
                    route.get().service());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            erreur(reponse, 503, "service-indisponible", "Requête interrompue.", route.get().service());
        }
    }

    private static String baseExterne(HttpServletRequest r) {
        return r.getScheme() + "://" + r.getServerName() + ":" + r.getServerPort() + r.getContextPath();
    }

    private static void erreur(HttpServletResponse reponse, int status, String type, String message, String service) throws IOException {
        reponse.setStatus(status);
        reponse.setContentType("application/problem+json");
        reponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String json = "{\"type\":\"https://unishop.tn/erreurs/" + type + "\",\"title\":\"" + titre(status) + "\",\"status\":" + status
                + ",\"detail\":\"" + message.replace("\"", "'") + "\",\"service\":\"passerelle-api\""
                + (service == null ? "" : ",\"serviceCible\":\"" + service + "\"")
                + ",\"correlationId\":\"" + CorrelationFilter.courant() + "\"}";
        reponse.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
    }

    private static String titre(int status) {
        return switch (status) {
            case 404 -> "Not Found";
            case 504 -> "Gateway Timeout";
            default -> "Service Unavailable";
        };
    }
}
