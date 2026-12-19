package tn.unishop.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Données d'entrée invalides (traduite en HTTP 400). Contient le détail champ → message. */
public class ValidationException extends UniShopException {
    private final Map<String, String> erreurs;

    public ValidationException(Map<String, String> erreurs) {
        super("Les données envoyées sont invalides.");
        this.erreurs = Collections.unmodifiableMap(new LinkedHashMap<>(erreurs));
    }

    public ValidationException(String champ, String message) {
        this(Map.of(champ, message));
    }

    public Map<String, String> getErreurs() { return erreurs; }

    /** Premier message d'erreur, pratique pour l'affichage dans les JSP. */
    public String getPremierMessage() {
        return erreurs.values().stream().findFirst().orElse(getMessage());
    }
}
