package tn.unishop.exception;

/** Règle métier violée : stock insuffisant, transition de statut interdite... (HTTP 409). */
public class BusinessRuleException extends UniShopException {
    public BusinessRuleException(String message) { super(message); }
}
