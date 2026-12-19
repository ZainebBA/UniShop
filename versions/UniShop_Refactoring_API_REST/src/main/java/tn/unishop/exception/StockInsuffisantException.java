package tn.unishop.exception;

/** Stock disponible inférieur à la quantité demandée (HTTP 409). */
public class StockInsuffisantException extends BusinessRuleException {
    public StockInsuffisantException(String produit, int disponible, int demande) {
        super("Stock insuffisant pour « " + produit + " » : " + disponible
                + " disponible(s), " + demande + " demandé(s).");
    }
}
