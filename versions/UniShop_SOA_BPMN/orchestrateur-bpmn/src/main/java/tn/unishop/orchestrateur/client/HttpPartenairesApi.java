package tn.unishop.orchestrateur.client;

import com.fasterxml.jackson.databind.JsonNode;
import tn.unishop.orchestrateur.client.Modeles.LivraisonInfo;
import tn.unishop.orchestrateur.client.Modeles.ResultatPaiement;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Implémentation HTTP de {@link PartenairesApi}. */
public class HttpPartenairesApi implements PartenairesApi {
    private final JsonHttpClient paiement;
    private final JsonHttpClient livraison;
    private final JsonHttpClient notification;

    public HttpPartenairesApi(JsonHttpClient paiement, JsonHttpClient livraison, JsonHttpClient notification) {
        this.paiement = paiement;
        this.livraison = livraison;
        this.notification = notification;
    }

    @Override
    public ResultatPaiement payer(String reference, BigDecimal montant, String moyenPaiement, String client) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("reference", reference);
        corps.put("montant", montant);
        corps.put("moyenPaiement", moyenPaiement);
        corps.put("client", client);
        JsonHttpClient.Reponse r = paiement.postBrut("/paiements", corps);
        JsonNode p = r.corps();
        if (r.status() == 201) return new ResultatPaiement(true, p.get("transactionId").asText(), null);
        if (r.status() == 402) return new ResultatPaiement(false, p.get("transactionId").asText(), p.get("motif").asText());
        throw new ServiceException("Service Paiement", r.status(),
                p != null && p.has("message") ? p.get("message").asText() : "réponse inattendue");
    }

    @Override
    public void rembourser(String transactionId) {
        paiement.post("/paiements/" + transactionId + "/remboursement", null);
    }

    @Override
    public LivraisonInfo planifierLivraison(int commandeId, String client, String adresse, String callbackUrl) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("commandeId", commandeId);
        corps.put("client", client);
        corps.put("adresse", adresse);
        corps.put("callbackUrl", callbackUrl);
        JsonNode l = livraison.post("/livraisons", corps);
        return new LivraisonInfo(l.get("numeroSuivi").asText(), l.get("transporteur").asText(), l.get("dateEstimee").asText());
    }

    @Override
    public void notifier(String destinataire, String sujet, String message, String reference) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("destinataire", destinataire);
        corps.put("sujet", sujet);
        corps.put("message", message);
        corps.put("reference", reference);
        notification.post("/notifications", corps);
    }
}
