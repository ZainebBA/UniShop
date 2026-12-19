package tn.unishop.orchestrateur.processus;

/**
 * Contrat entre le modèle BPMN et le code Java : clé du processus, noms des variables,
 * codes d'erreur BPMN et nom du message. Toute modification du .bpmn doit rester cohérente avec ces constantes.
 */
public final class ProcessusCommande {
    public static final String CLE = "Processus_TraitementCommande";

    // Erreurs métier BPMN (interceptées par des événements de bordure)
    public static final String ERREUR_STOCK = "STOCK_INSUFFISANT";
    public static final String ERREUR_PAIEMENT = "PAIEMENT_REFUSE";

    // Message reçu du service Livraison
    public static final String MESSAGE_LIVRAISON = "LivraisonConfirmee";

    // Variables de processus
    public static final String CLIENT_NOM = "clientNom";
    public static final String CLIENT_EMAIL = "clientEmail";
    public static final String LIGNES_JSON = "lignesJson";
    public static final String ADRESSE = "adresseLivraison";
    public static final String MOYEN_PAIEMENT = "moyenPaiement";
    public static final String SEUIL_VALIDATION = "seuilValidation";
    public static final String DELAI_LIVRAISON = "delaiLivraison";
    public static final String DISPONIBLE = "disponible";
    public static final String MONTANT_ESTIME = "montantEstime";
    public static final String MOTIF_REFUS = "motifRefus";
    public static final String COMMANDE_ID = "commandeId";
    public static final String MONTANT_TOTAL = "montantTotal";
    public static final String STATUT_COMMANDE = "statutCommande";
    public static final String TRANSACTION_ID = "transactionId";
    public static final String APPROUVE = "approuve";
    public static final String COMMENTAIRE = "commentaireValidation";
    public static final String NUMERO_SUIVI = "numeroSuivi";
    public static final String TRANSPORTEUR = "transporteur";
    public static final String DATE_LIVRAISON = "dateLivraison";
    /** Variable locale (paramètre d'entrée) des tâches de notification. */
    public static final String TYPE_NOTIFICATION = "typeNotification";

    private ProcessusCommande() { }
}
