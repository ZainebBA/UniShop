package tn.unishop.web.api;

import tn.unishop.dto.ApiError;
import tn.unishop.exception.BusinessRuleException;
import tn.unishop.exception.ResourceNotFoundException;
import tn.unishop.exception.ValidationException;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Traduction centralisée des exceptions en réponses HTTP :
 * <pre>
 * ValidationException        → 400 Bad Request (avec détails par champ)
 * ResourceNotFoundException  → 404 Not Found
 * BusinessRuleException      → 409 Conflict (stock insuffisant, transition interdite...)
 * ApiException               → son propre code (400, 404, 405, 415)
 * toute autre exception      → 500 (message générique, détail uniquement dans les logs)
 * </pre>
 */
public final class ApiExceptionMapper {
    private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class.getName());

    private ApiExceptionMapper() { }

    public static ApiResponse toResponse(Throwable e, String path) {
        if (e instanceof ValidationException v) {
            return erreur(400, v.getMessage(), path, v.getErreurs());
        }
        if (e instanceof ResourceNotFoundException) {
            return erreur(404, e.getMessage(), path, null);
        }
        if (e instanceof BusinessRuleException) {
            return erreur(409, e.getMessage(), path, null);
        }
        if (e instanceof ApiException a) {
            ApiResponse r = erreur(a.getStatus(), a.getMessage(), path, null);
            return a.getAllow() == null ? r : new ApiResponse(r.status(), r.body(), Map.of("Allow", a.getAllow()));
        }
        LOG.log(Level.SEVERE, "Erreur non gérée sur " + path, e);
        return erreur(500, "Une erreur interne est survenue. Réessayez plus tard.", path, null);
    }

    private static ApiResponse erreur(int status, String message, String path, Map<String, String> details) {
        return ApiResponse.status(status, ApiError.of(status, libelle(status), message, path, details));
    }

    static String libelle(int status) {
        return switch (status) {
            case 400 -> "Bad Request";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            case 409 -> "Conflict";
            case 415 -> "Unsupported Media Type";
            case 503 -> "Service Unavailable";
            default -> "Internal Server Error";
        };
    }
}
