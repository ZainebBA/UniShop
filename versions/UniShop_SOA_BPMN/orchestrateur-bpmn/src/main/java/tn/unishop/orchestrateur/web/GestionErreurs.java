package tn.unishop.orchestrateur.web;

import org.camunda.bpm.engine.ProcessEngineException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Erreurs de la façade REST au format JSON. */
@RestControllerAdvice
public class GestionErreurs {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> requeteInvalide(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", e.getMessage()));
    }

    @ExceptionHandler(ProcessEngineException.class)
    public ResponseEntity<Map<String, Object>> erreurMoteur(ProcessEngineException e) {
        return ResponseEntity.status(500).body(Map.of("status", 500, "message", "Erreur du moteur BPMN : " + e.getMessage()));
    }
}
