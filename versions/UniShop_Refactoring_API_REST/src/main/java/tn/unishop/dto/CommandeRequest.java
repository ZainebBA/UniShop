package tn.unishop.dto;

import java.util.List;

/**
 * Demande de commande (POST /api/commandes) :
 * <pre>{ "client": {"nom": "...", "email": "..."}, "lignes": [ {"produitId": 1, "quantite": 2} ] }</pre>
 * Le formulaire JSP construit le même objet avec une seule ligne : un seul chemin métier.
 */
public record CommandeRequest(ClientRequest client, List<LigneRequest> lignes) {
    public static CommandeRequest unProduit(String nom, String email, Integer produitId, Integer quantite) {
        return new CommandeRequest(new ClientRequest(nom, email), List.of(new LigneRequest(produitId, quantite)));
    }
}
