package tn.unishop.orchestrateur;

import tn.unishop.orchestrateur.client.Modeles.CommandeInfo;
import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;
import tn.unishop.orchestrateur.client.Modeles.LivraisonInfo;
import tn.unishop.orchestrateur.client.Modeles.ProduitInfo;
import tn.unishop.orchestrateur.client.Modeles.ResultatPaiement;
import tn.unishop.orchestrateur.client.PartenairesApi;
import tn.unishop.orchestrateur.client.ServiceException;
import tn.unishop.orchestrateur.client.ServiceIndisponibleException;
import tn.unishop.orchestrateur.client.UniShopApi;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Doublures des services Web : elles enregistrent dans un JOURNAL chaque appel reçu,
 * ce qui permet de vérifier l'ordre exact dans lequel l'orchestrateur coordonne les services.
 */
final class FauxServices {
    final List<String> journal = new ArrayList<>();
    final Map<Integer, ProduitInfo> catalogue = new HashMap<>();
    boolean stockPrisEntreTemps;
    boolean uniShopEnPanne;
    boolean notificationEnPanne;

    FauxServices() {
        catalogue.put(1, new ProduitInfo(1, "Ordinateur portable", new BigDecimal("1899.00"), 12));
        catalogue.put(2, new ProduitInfo(2, "Souris sans fil", new BigDecimal("49.90"), 40));
        catalogue.put(4, new ProduitInfo(4, "Casque audio", new BigDecimal("119.50"), 2));
    }

    final UniShopApi uniShop = new UniShopApi() {
        @Override public Optional<ProduitInfo> produit(int id) {
            if (uniShopEnPanne) throw new ServiceIndisponibleException("API UniShop injoignable");
            journal.add("UniShop GET produit " + id);
            return Optional.ofNullable(catalogue.get(id));
        }
        @Override public CommandeInfo creerCommande(String nom, String email, List<LigneDemandee> lignes) {
            journal.add("UniShop POST commande");
            if (stockPrisEntreTemps) throw new ServiceException("API UniShop", 409, "Stock insuffisant");
            BigDecimal total = lignes.stream()
                    .map(l -> catalogue.get(l.produitId()).prix().multiply(BigDecimal.valueOf(l.quantite())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new CommandeInfo(7, total, "EN_ATTENTE");
        }
        @Override public void changerStatut(int id, String statut) { journal.add("UniShop PATCH commande " + id + " " + statut); }
        @Override public void annulerCommande(int id) { journal.add("UniShop annulation commande " + id); }
    };

    final PartenairesApi partenaires = new PartenairesApi() {
        @Override public ResultatPaiement payer(String reference, BigDecimal montant, String moyen, String client) {
            journal.add("Paiement " + reference + " " + montant.stripTrailingZeros().toPlainString());
            return "CARTE_REFUSEE".equals(moyen)
                    ? new ResultatPaiement(false, "PAY-2", "Carte refusée par la banque.")
                    : new ResultatPaiement(true, "PAY-1", null);
        }
        @Override public void rembourser(String transactionId) { journal.add("Remboursement " + transactionId); }
        @Override public LivraisonInfo planifierLivraison(int commandeId, String client, String adresse, String callbackUrl) {
            journal.add("Livraison planifiée " + commandeId);
            return new LivraisonInfo("TRK-1", "UniExpress", "2026-12-21");
        }
        @Override public void notifier(String destinataire, String sujet, String message, String reference) {
            if (notificationEnPanne) throw new ServiceIndisponibleException("Service Notification injoignable");
            journal.add("Notification " + sujet);
        }
    };
}
