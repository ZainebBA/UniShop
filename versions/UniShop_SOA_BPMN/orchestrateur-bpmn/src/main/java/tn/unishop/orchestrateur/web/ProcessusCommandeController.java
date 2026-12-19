package tn.unishop.orchestrateur.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.camunda.bpm.engine.HistoryService;
import org.camunda.bpm.engine.MismatchingMessageCorrelationException;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.TaskService;
import org.camunda.bpm.engine.history.HistoricActivityInstance;
import org.camunda.bpm.engine.history.HistoricProcessInstance;
import org.camunda.bpm.engine.history.HistoricVariableInstance;
import org.camunda.bpm.engine.runtime.Incident;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.camunda.bpm.engine.task.Task;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.unishop.orchestrateur.client.JsonHttpClient;
import tn.unishop.orchestrateur.client.Modeles.LigneDemandee;
import tn.unishop.orchestrateur.config.OrchestrateurProperties;

import java.net.URI;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static tn.unishop.orchestrateur.processus.ProcessusCommande.*;

/**
 * Façade REST de l'orchestrateur : c'est ELLE que les clients (front-end, Postman) appellent.
 * Ils ne connaissent ni UniShop, ni le paiement, ni la livraison : l'orchestrateur expose
 * un service composite « traiter une commande » et coordonne les services sous-jacents.
 * <pre>
 * POST /api/processus/commandes                       démarrer le processus        → 202
 * GET  /api/processus/commandes                       instances récentes
 * GET  /api/processus/commandes/{processInstanceId}   état, étapes franchies, variables, incidents
 * GET  /api/processus/taches                          tâches humaines en attente
 * POST /api/processus/taches/{taskId}/decision        valider / refuser une commande
 * POST /api/processus/livraisons/confirmation         rappel du service Livraison (message BPMN)
 * </pre>
 */
@RestController
@RequestMapping("/api/processus")
public class ProcessusCommandeController {
    private final RuntimeService runtime;
    private final HistoryService historique;
    private final TaskService taches;
    private final OrchestrateurProperties props;

    public ProcessusCommandeController(RuntimeService runtime, HistoryService historique, TaskService taches,
                                       OrchestrateurProperties props) {
        this.runtime = runtime;
        this.historique = historique;
        this.taches = taches;
        this.props = props;
    }

    @PostMapping("/commandes")
    public ResponseEntity<Map<String, Object>> demarrer(@RequestBody DemandeCommande demande) throws JsonProcessingException {
        valider(demande);
        Map<String, Object> variables = new HashMap<>();
        variables.put(CLIENT_NOM, demande.client().nom().trim());
        variables.put(CLIENT_EMAIL, demande.client().email().trim());
        variables.put(LIGNES_JSON, JsonHttpClient.JSON.writeValueAsString(demande.lignes()));
        variables.put(ADRESSE, demande.adresseLivraison().trim());
        variables.put(MOYEN_PAIEMENT, demande.moyenPaiement() == null ? "CARTE_OK" : demande.moyenPaiement());
        variables.put(SEUIL_VALIDATION, props.seuilValidation());
        variables.put(DELAI_LIVRAISON, demande.delaiLivraison() == null ? props.delaiLivraison() : demande.delaiLivraison());

        String businessKey = "DEM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ProcessInstance instance = runtime.startProcessInstanceByKey(CLE, businessKey, variables);

        Map<String, Object> reponse = new LinkedHashMap<>();
        reponse.put("processInstanceId", instance.getId());
        reponse.put("businessKey", businessKey);
        reponse.put("suivi", "/api/processus/commandes/" + instance.getId());
        reponse.put("cockpit", "/camunda/app/cockpit/default/#/process-instance/" + instance.getId());
        return ResponseEntity.accepted().location(URI.create("/api/processus/commandes/" + instance.getId())).body(reponse);
    }

    @GetMapping("/commandes")
    public List<Map<String, Object>> lister() {
        return historique.createHistoricProcessInstanceQuery().processDefinitionKey(CLE)
                .orderByProcessInstanceStartTime().desc().listPage(0, 50).stream()
                .map(h -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("processInstanceId", h.getId());
                    m.put("businessKey", h.getBusinessKey());
                    m.put("etat", h.getState());
                    m.put("debut", h.getStartTime());
                    m.put("fin", h.getEndTime());
                    m.put("evenementDeFin", h.getEndActivityId());
                    return m;
                }).toList();
    }

    @GetMapping("/commandes/{id}")
    public ResponseEntity<Map<String, Object>> etat(@PathVariable String id) {
        HistoricProcessInstance h = historique.createHistoricProcessInstanceQuery().processInstanceId(id).singleResult();
        if (h == null) return ResponseEntity.notFound().build();

        List<Map<String, Object>> etapes = historique.createHistoricActivityInstanceQuery().processInstanceId(id)
                .orderByHistoricActivityInstanceStartTime().asc().orderPartiallyByOccurrence().asc().list().stream()
                .map(ProcessusCommandeController::etape).toList();

        Map<String, Object> variables = new TreeMap<>();
        for (HistoricVariableInstance v : historique.createHistoricVariableInstanceQuery().processInstanceId(id).list()) {
            if (v.getActivityInstanceId() == null || v.getActivityInstanceId().equals(id)) variables.put(v.getName(), v.getValue());
        }

        Map<String, Object> reponse = new LinkedHashMap<>();
        reponse.put("processInstanceId", id);
        reponse.put("businessKey", h.getBusinessKey());
        reponse.put("etat", h.getState());
        reponse.put("enCours", etapes.stream().filter(e -> e.get("fin") == null).map(e -> e.get("nom")).toList());
        reponse.put("etapes", etapes);
        reponse.put("variables", variables);
        reponse.put("incidents", runtime.createIncidentQuery().processInstanceId(id).list().stream()
                .map(Incident::getIncidentMessage).toList());
        return ResponseEntity.ok(reponse);
    }

    @GetMapping("/taches")
    public List<Map<String, Object>> tachesEnAttente() {
        return taches.createTaskQuery().processDefinitionKey(CLE).active().orderByTaskCreateTime().asc().list().stream()
                .map(this::tache).toList();
    }

    @PostMapping("/taches/{taskId}/decision")
    public ResponseEntity<Map<String, Object>> decider(@PathVariable String taskId, @RequestBody Decision decision) {
        if (taches.createTaskQuery().taskId(taskId).count() == 0) return ResponseEntity.notFound().build();
        if (decision == null || decision.approuve() == null) throw new IllegalArgumentException("Le champ « approuve » est obligatoire.");
        Map<String, Object> variables = new HashMap<>();
        variables.put(APPROUVE, decision.approuve());
        variables.put(COMMENTAIRE, decision.commentaire() == null ? "" : decision.commentaire());
        taches.complete(taskId, variables);
        return ResponseEntity.ok(Map.of("taskId", taskId, "approuve", decision.approuve()));
    }

    /** Point de rappel du service Livraison : transforme l'appel HTTP en message BPMN. */
    @PostMapping("/livraisons/confirmation")
    public ResponseEntity<Map<String, Object>> livraisonConfirmee(@RequestBody ConfirmationLivraison confirmation) {
        if (confirmation == null || confirmation.commandeId() == null) throw new IllegalArgumentException("commandeId est obligatoire.");
        try {
            var resultat = runtime.createMessageCorrelation(MESSAGE_LIVRAISON)
                    .processInstanceVariableEquals(COMMANDE_ID, confirmation.commandeId())
                    .setVariable(DATE_LIVRAISON, confirmation.dateLivraison())
                    .correlateWithResult();
            return ResponseEntity.ok(Map.of("correle", true,
                    "processInstanceId", resultat.getExecution().getProcessInstanceId()));
        } catch (MismatchingMessageCorrelationException e) {
            // Aucune instance n'attend ce message (pas encore arrivée à l'attente, ou déjà terminée) :
            // 409 => le service Livraison retentera plus tard.
            return ResponseEntity.status(409).body(Map.of("correle", false,
                    "message", "Aucun processus n'attend la livraison de la commande " + confirmation.commandeId() + "."));
        }
    }

    // ------------------------------------------------------------------ utilitaires

    private Map<String, Object> tache(Task t) {
        Map<String, Object> vars = taches.getVariables(t.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("taskId", t.getId());
        m.put("nom", t.getName());
        m.put("processInstanceId", t.getProcessInstanceId());
        m.put("creee", t.getCreateTime());
        m.put("commandeId", vars.get(COMMANDE_ID));
        m.put("client", vars.get(CLIENT_NOM) + " <" + vars.get(CLIENT_EMAIL) + ">");
        m.put("montantTotal", vars.get(MONTANT_TOTAL));
        m.put("decision", "POST /api/processus/taches/" + t.getId() + "/decision {\"approuve\":true|false,\"commentaire\":\"...\"}");
        return m;
    }

    private static Map<String, Object> etape(HistoricActivityInstance a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getActivityId());
        m.put("nom", a.getActivityName() == null ? a.getActivityId() : a.getActivityName());
        m.put("type", a.getActivityType());
        m.put("debut", a.getStartTime());
        m.put("fin", a.getEndTime());
        return m;
    }

    private static void valider(DemandeCommande d) {
        if (d == null || d.client() == null) throw new IllegalArgumentException("Le client est obligatoire.");
        if (d.client().nom() == null || d.client().nom().isBlank()) throw new IllegalArgumentException("client.nom est obligatoire.");
        if (d.client().email() == null || !d.client().email().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("client.email est invalide.");
        }
        if (d.lignes() == null || d.lignes().isEmpty()) throw new IllegalArgumentException("La commande doit contenir au moins une ligne.");
        for (LigneDemandee l : d.lignes()) {
            if (l.produitId() <= 0 || l.quantite() <= 0) throw new IllegalArgumentException("Chaque ligne doit avoir produitId > 0 et quantite > 0.");
        }
        if (d.adresseLivraison() == null || d.adresseLivraison().isBlank()) throw new IllegalArgumentException("adresseLivraison est obligatoire.");
    }
}
