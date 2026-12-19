package tn.unishop.partenaires.livraison;

/**
 * Corps de POST /livraisons. callbackUrl : adresse que le service appellera quand le colis sera livré
 * (le service ne connaît pas l'orchestrateur : c'est l'appelant qui fournit son adresse de rappel).
 */
public record DemandeLivraison(Integer commandeId, String client, String adresse, String callbackUrl) { }
