package tn.unishop.service;

import tn.unishop.exception.ValidationException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Petit collecteur d'erreurs de validation : toutes les erreurs sont renvoyées d'un coup. */
final class Validation {
    static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final Map<String, String> erreurs = new LinkedHashMap<>();

    Validation requis(String champ, String valeur, int longueurMax) {
        if (valeur == null || valeur.isBlank()) {
            erreurs.putIfAbsent(champ, "Le champ « " + champ + " » est obligatoire.");
        } else if (valeur.trim().length() > longueurMax) {
            erreurs.putIfAbsent(champ, "Le champ « " + champ + " » ne doit pas dépasser " + longueurMax + " caractères.");
        }
        return this;
    }

    Validation verifier(boolean condition, String champ, String message) {
        if (!condition) erreurs.putIfAbsent(champ, message);
        return this;
    }

    boolean aDesErreurs() { return !erreurs.isEmpty(); }

    void lancerSiErreurs() {
        if (aDesErreurs()) throw new ValidationException(erreurs);
    }

    static String nettoyer(String s) { return s == null ? null : s.trim(); }
}
