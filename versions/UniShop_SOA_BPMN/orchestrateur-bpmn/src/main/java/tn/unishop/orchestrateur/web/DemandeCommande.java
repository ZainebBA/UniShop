package tn.unishop.orchestrateur.web;

import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;

import java.util.List;

/**
 * Corps de POST /api/processus/commandes :
 * <pre>
 * { "client": {"nom": "Amira", "email": "amira@exemple.tn"},
 *   "lignes": [ {"produitId": 2, "quantite": 3} ],
 *   "adresseLivraison": "12 rue de Marseille, Tunis",
 *   "moyenPaiement": "CARTE_OK",          // CARTE_REFUSEE pour simuler un refus
 *   "delaiLivraison": "PT2M" }            // optionnel (défaut : orchestrateur.delai-livraison)
 * </pre>
 */
public record DemandeCommande(Client client, List<LigneDemandee> lignes, String adresseLivraison,
                              String moyenPaiement, String delaiLivraison) {
    public record Client(String nom, String email) { }
}
