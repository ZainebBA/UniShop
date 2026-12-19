package tn.unishop.orchestrateur.client;

import java.math.BigDecimal;

/** Données échangées avec les services Web (vue de l'orchestrateur, indépendante des modèles internes). */
public final class Modeles {
    private Modeles() { }

    /** Ligne demandée par le client. */
    public record LigneDemandee(int produitId, int quantite) { }

    /** Produit vu depuis l'API UniShop. */
    public record ProduitInfo(int id, String nom, BigDecimal prix, int stock) { }

    /** Commande créée dans UniShop. */
    public record CommandeInfo(int id, BigDecimal montantTotal, String statut) { }

    /** Résultat d'une demande de paiement. */
    public record ResultatPaiement(boolean autorise, String transactionId, String motif) { }

    /** Livraison planifiée par le transporteur. */
    public record LivraisonInfo(String numeroSuivi, String transporteur, String dateEstimee) { }
}
