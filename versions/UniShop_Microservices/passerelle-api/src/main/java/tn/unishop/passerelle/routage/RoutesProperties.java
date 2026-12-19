package tn.unishop.passerelle.routage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Optional;

/**
 * Table de routage (application.yaml, clé « passerelle »).
 * @param routes          préfixe(s) d'URL → microservice
 * @param cheminsInternes chemins JAMAIS exposés à l'extérieur (API réservées aux services)
 * @param bus             adresse de santé du bus d'événements (affichage uniquement)
 */
@ConfigurationProperties(prefix = "passerelle")
public record RoutesProperties(List<Route> routes, List<String> cheminsInternes, String bus, int delaiMs) {

    public record Route(String service, String url, List<String> prefixes) { }

    /** Route dont un préfixe correspond au chemin (le plus long préfixe l'emporte). */
    public Optional<Route> trouver(String chemin) {
        Route meilleure = null;
        int longueur = -1;
        for (Route r : routes) {
            for (String p : r.prefixes()) {
                boolean correspond = chemin.equals(p) || chemin.startsWith(p + "/");
                if (correspond && p.length() > longueur) {
                    meilleure = r;
                    longueur = p.length();
                }
            }
        }
        return Optional.ofNullable(meilleure);
    }

    public boolean estInterne(String chemin) {
        return cheminsInternes != null && cheminsInternes.stream().anyMatch(p -> chemin.equals(p) || chemin.startsWith(p + "/"));
    }
}
