package tn.unishop.notification.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Identifiant de corrélation : reçu de l'appelant (en-tête X-Correlation-Id) ou créé ici,
 * placé dans les journaux (MDC « cid ») et renvoyé dans la réponse. Il est propagé aux appels
 * REST sortants et aux événements : une même commande se suit ainsi dans les logs de tous les services.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {
    public static final String ENTETE = "X-Correlation-Id";
    public static final String CLE_MDC = "cid";

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        String id = requete.getHeader(ENTETE);
        if (id == null || id.isBlank() || id.length() > 64) id = UUID.randomUUID().toString();
        MDC.put(CLE_MDC, id);
        reponse.setHeader(ENTETE, id);
        try {
            chaine.doFilter(requete, reponse);
        } finally {
            MDC.remove(CLE_MDC);
        }
    }

    /** Identifiant de la requête en cours (ou un nouvel identifiant hors requête HTTP). */
    public static String courant() {
        String id = MDC.get(CLE_MDC);
        return id != null ? id : UUID.randomUUID().toString();
    }
}
