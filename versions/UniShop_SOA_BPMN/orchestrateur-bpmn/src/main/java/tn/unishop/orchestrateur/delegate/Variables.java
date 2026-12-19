package tn.unishop.orchestrateur.delegate;

import com.fasterxml.jackson.core.type.TypeReference;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import tn.unishop.orchestrateur.client.JsonHttpClient;
import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;

import java.io.IOException;
import java.util.List;

/** Lecture typée des variables de processus. */
final class Variables {
    private Variables() { }

    static String texte(DelegateExecution e, String nom) {
        Object v = e.getVariable(nom);
        return v == null ? null : v.toString();
    }

    static int entier(DelegateExecution e, String nom) {
        Object v = e.getVariable(nom);
        if (v instanceof Number n) return n.intValue();
        throw new IllegalStateException("Variable entière « " + nom + " » absente.");
    }

    static double decimal(DelegateExecution e, String nom) {
        Object v = e.getVariable(nom);
        if (v instanceof Number n) return n.doubleValue();
        throw new IllegalStateException("Variable numérique « " + nom + " » absente.");
    }

    /** Les lignes sont stockées en JSON (lisible dans Cockpit, sans sérialisation Java). */
    static List<LigneDemandee> lignes(DelegateExecution e, String nom) {
        try {
            return JsonHttpClient.JSON.readValue(texte(e, nom), new TypeReference<List<LigneDemandee>>() { });
        } catch (IOException | IllegalArgumentException ex) {
            throw new IllegalStateException("Variable « " + nom + " » illisible : " + ex.getMessage(), ex);
        }
    }
}
