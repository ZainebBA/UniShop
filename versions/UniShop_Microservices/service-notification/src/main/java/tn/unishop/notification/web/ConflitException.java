package tn.unishop.notification.web;

import java.util.Map;

/** Règle métier violée → 409 (avec détails éventuels). */
public class ConflitException extends RuntimeException {
    private final Map<String, Object> details;

    public ConflitException(String message) { this(message, Map.of()); }

    public ConflitException(String message, Map<String, Object> details) {
        super(message);
        this.details = details;
    }

    public Map<String, Object> details() { return details; }
}
