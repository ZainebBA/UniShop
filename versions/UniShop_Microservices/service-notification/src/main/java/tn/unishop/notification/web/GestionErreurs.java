package tn.unishop.notification.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Format d'erreur commun à TOUS les microservices : application/problem+json (RFC 7807).
 * Chaque service garde son propre code, mais le contrat d'erreur est identique.
 */
@RestControllerAdvice
public class GestionErreurs {
    private static final Logger LOG = LoggerFactory.getLogger(GestionErreurs.class);

    @ExceptionHandler(RessourceIntrouvableException.class)
    public ProblemDetail introuvable(RessourceIntrouvableException e) {
        return probleme(HttpStatus.NOT_FOUND, "ressource-introuvable", e.getMessage(), null);
    }

    @ExceptionHandler(ConflitException.class)
    public ProblemDetail conflit(ConflitException e) {
        return probleme(HttpStatus.CONFLICT, "regle-metier", e.getMessage(), e.details());
    }

    @ExceptionHandler(ServiceIndisponibleException.class)
    public ProblemDetail indisponible(ServiceIndisponibleException e) {
        LOG.warn("Dépendance indisponible : {}", e.getMessage());
        return probleme(HttpStatus.SERVICE_UNAVAILABLE, "service-indisponible", e.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalide(MethodArgumentNotValidException e) {
        Map<String, Object> champs = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> champs.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return probleme(HttpStatus.BAD_REQUEST, "donnees-invalides", "Les données envoyées sont invalides.", champs);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, IllegalArgumentException.class})
    public ProblemDetail illisible(Exception e) {
        String message = e instanceof IllegalArgumentException ? e.getMessage() : "Corps JSON illisible ou mal formé.";
        return probleme(HttpStatus.BAD_REQUEST, "requete-invalide", message, null);
    }

    private static ProblemDetail probleme(HttpStatus status, String type, String message, Map<String, Object> details) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, message);
        p.setType(URI.create("https://unishop.tn/erreurs/" + type));
        p.setTitle(status.getReasonPhrase());
        p.setProperty("service", "service-notification");
        p.setProperty("correlationId", CorrelationFilter.courant());
        if (details != null && !details.isEmpty()) p.setProperty("details", details);
        return p;
    }
}
