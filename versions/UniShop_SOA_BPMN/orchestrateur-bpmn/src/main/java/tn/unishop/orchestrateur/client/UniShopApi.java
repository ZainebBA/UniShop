package tn.unishop.orchestrateur.client;

import tn.unishop.orchestrateur.client.Modeles.CommandeInfo;
import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;
import tn.unishop.orchestrateur.client.Modeles.ProduitInfo;

import java.util.List;
import java.util.Optional;

/**
 * Contrat du service Web UniShop tel que l'orchestrateur le consomme
 * (sous-ensemble de l'API REST de l'évaluation 2).
 */
public interface UniShopApi {
    /** GET /api/produits/{id} — vide si le produit n'existe pas (404). */
    Optional<ProduitInfo> produit(int id);

    /** POST /api/commandes — ServiceException 409 si le stock est insuffisant, 404 si un produit a disparu. */
    CommandeInfo creerCommande(String nomClient, String emailClient, List<LigneDemandee> lignes);

    /** PATCH /api/commandes/{id} {"statut": ...} */
    void changerStatut(int commandeId, String statut);

    /** POST /api/commandes/{id}/annulation — restitue le stock. */
    void annulerCommande(int commandeId);
}
