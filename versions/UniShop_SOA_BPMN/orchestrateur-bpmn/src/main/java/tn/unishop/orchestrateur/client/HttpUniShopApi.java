package tn.unishop.orchestrateur.client;

import com.fasterxml.jackson.databind.JsonNode;
import tn.unishop.orchestrateur.client.Modeles.CommandeInfo;
import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;
import tn.unishop.orchestrateur.client.Modeles.ProduitInfo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Implémentation HTTP de {@link UniShopApi} : consommation de l'API REST UniShop. */
public class HttpUniShopApi implements UniShopApi {
    private final JsonHttpClient http;

    public HttpUniShopApi(JsonHttpClient http) {
        this.http = http;
    }

    @Override
    public Optional<ProduitInfo> produit(int id) {
        try {
            JsonNode p = http.get("/produits/" + id);
            return Optional.of(new ProduitInfo(p.get("id").asInt(), p.get("nom").asText(),
                    p.get("prix").decimalValue(), p.get("stock").asInt()));
        } catch (ServiceException e) {
            if (e.status() == 404) return Optional.empty();
            throw e;
        }
    }

    @Override
    public CommandeInfo creerCommande(String nomClient, String emailClient, List<LigneDemandee> lignes) {
        Map<String, Object> corps = Map.of(
                "client", Map.of("nom", nomClient, "email", emailClient),
                "lignes", lignes.stream().map(l -> Map.of("produitId", l.produitId(), "quantite", l.quantite())).toList());
        JsonNode c = http.post("/commandes", corps);
        return new CommandeInfo(c.get("id").asInt(), c.get("montantTotal").decimalValue(), c.get("statut").asText());
    }

    @Override
    public void changerStatut(int commandeId, String statut) {
        http.patch("/commandes/" + commandeId, Map.of("statut", statut));
    }

    @Override
    public void annulerCommande(int commandeId) {
        http.post("/commandes/" + commandeId + "/annulation", null);
    }
}
