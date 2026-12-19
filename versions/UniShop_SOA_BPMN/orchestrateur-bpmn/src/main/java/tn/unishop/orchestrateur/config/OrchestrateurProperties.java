package tn.unishop.orchestrateur.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Paramètres « orchestrateur.* » de application.yaml. */
@ConfigurationProperties(prefix = "orchestrateur")
public record OrchestrateurProperties(
        String unishopApiUrl,
        String partenairesUrl,
        String urlPublique,
        double seuilValidation,
        String delaiLivraison,
        int timeoutSecondes) {

    /** URL que le service Livraison appellera pour confirmer la livraison. */
    public String urlRappelLivraison() {
        return urlPublique + "/api/processus/livraisons/confirmation";
    }
}
