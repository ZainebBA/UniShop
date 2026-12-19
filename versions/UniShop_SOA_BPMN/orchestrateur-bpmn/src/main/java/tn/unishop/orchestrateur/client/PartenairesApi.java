package tn.unishop.orchestrateur.client;

import tn.unishop.orchestrateur.client.Modeles.LivraisonInfo;
import tn.unishop.orchestrateur.client.Modeles.ResultatPaiement;

import java.math.BigDecimal;

/** Contrats des services Web partenaires (Paiement, Livraison, Notification). */
public interface PartenairesApi {
    /** POST /paiements — 201 autorisé, 402 refusé. */
    ResultatPaiement payer(String reference, BigDecimal montant, String moyenPaiement, String client);

    /** POST /paiements/{transactionId}/remboursement */
    void rembourser(String transactionId);

    /** POST /livraisons — le service rappellera callbackUrl quand le colis sera livré. */
    LivraisonInfo planifierLivraison(int commandeId, String client, String adresse, String callbackUrl);

    /** POST /notifications */
    void notifier(String destinataire, String sujet, String message, String reference);
}
