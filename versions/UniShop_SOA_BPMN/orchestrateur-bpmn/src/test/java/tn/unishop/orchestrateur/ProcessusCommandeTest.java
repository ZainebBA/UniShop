package tn.unishop.orchestrateur;

import org.camunda.bpm.engine.runtime.Job;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.camunda.bpm.engine.test.Deployment;
import org.camunda.bpm.engine.test.junit5.ProcessEngineExtension;
import org.camunda.bpm.engine.test.mock.Mocks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import tn.unishop.orchestrateur.config.OrchestrateurProperties;
import tn.unishop.orchestrateur.delegate.AnnulerCommandeDelegate;
import tn.unishop.orchestrateur.delegate.ChangerStatutCommandeDelegate;
import tn.unishop.orchestrateur.delegate.CreerCommandeDelegate;
import tn.unishop.orchestrateur.delegate.DebiterPaiementDelegate;
import tn.unishop.orchestrateur.delegate.NotifierClientDelegate;
import tn.unishop.orchestrateur.delegate.PlanifierLivraisonDelegate;
import tn.unishop.orchestrateur.delegate.RembourserPaiementDelegate;
import tn.unishop.orchestrateur.delegate.VerifierDisponibiliteDelegate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.assertThat;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.complete;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.init;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.managementService;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.runtimeService;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.task;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.withVariables;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du processus BPMN EXÉCUTÉ par un vrai moteur Camunda (en mémoire).
 * Les services Web sont remplacés par des doublures qui journalisent les appels :
 * on vérifie ainsi le rôle de l'orchestrateur — QUEL service est appelé, DANS QUEL ORDRE,
 * et ce qui se passe en cas de refus, d'erreur ou d'attente.
 */
@Deployment(resources = "bpmn/processus-commande.bpmn")
@DisplayName("Processus BPMN « Traitement d'une commande » (moteur Camunda 7)")
class ProcessusCommandeTest {

    @RegisterExtension
    static ProcessEngineExtension moteur = ProcessEngineExtension.builder().build();

    private FauxServices services;

    @BeforeEach
    void brancherLesServices() {
        init(moteur.getProcessEngine());
        services = new FauxServices();
        OrchestrateurProperties props = new OrchestrateurProperties("http://unishop", "http://partenaires",
                "http://orchestrateur", 500, "P7D", 5);
        Mocks.register("verifierDisponibiliteDelegate", new VerifierDisponibiliteDelegate(services.uniShop));
        Mocks.register("creerCommandeDelegate", new CreerCommandeDelegate(services.uniShop));
        Mocks.register("debiterPaiementDelegate", new DebiterPaiementDelegate(services.partenaires));
        Mocks.register("rembourserPaiementDelegate", new RembourserPaiementDelegate(services.partenaires));
        Mocks.register("annulerCommandeDelegate", new AnnulerCommandeDelegate(services.uniShop));
        Mocks.register("changerStatutCommandeDelegate", new ChangerStatutCommandeDelegate(services.uniShop));
        Mocks.register("planifierLivraisonDelegate", new PlanifierLivraisonDelegate(services.partenaires, props));
        Mocks.register("notifierClientDelegate", new NotifierClientDelegate(services.partenaires));
    }

    @AfterEach
    void reinitialiser() {
        Mocks.reset();
    }

    private ProcessInstance demarrer(String lignesJson, String moyenPaiement) {
        Map<String, Object> v = new HashMap<>();
        v.put("clientNom", "Amira Ben Salah");
        v.put("clientEmail", "amira@exemple.tn");
        v.put("lignesJson", lignesJson);
        v.put("adresseLivraison", "12 rue de Marseille, Tunis");
        v.put("moyenPaiement", moyenPaiement);
        v.put("seuilValidation", 500.0);
        v.put("delaiLivraison", "P7D");
        return runtimeService().startProcessInstanceByKey("Processus_TraitementCommande", "DEM-TEST", v);
    }

    /** Exécute les jobs asynchrones prêts (comme le ferait le job executor), sans les minuteries futures. */
    private void executerJobs() {
        List<Job> jobs;
        while (!(jobs = managementService().createJobQuery().executable().list()).isEmpty()) {
            jobs.forEach(j -> managementService().executeJob(j.getId()));
        }
    }

    private void livraisonConfirmee() {
        runtimeService().createMessageCorrelation("LivraisonConfirmee")
                .processInstanceVariableEquals("commandeId", 7).correlate();
        executerJobs();
    }

    private static String chaineDesCauses(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = e; t != null; t = t.getCause()) sb.append(t.getMessage()).append(" | ");
        return sb.toString();
    }

    @Test
    @DisplayName("Chemin nominal : petit montant, pas de validation, livraison confirmée par message")
    void cheminNominal() {
        ProcessInstance pi = demarrer("[{\"produitId\":2,\"quantite\":2}]", "CARTE_OK");
        assertThat(pi).isWaitingAt("Task_VerifierDisponibilite"); // asyncBefore : la requête de démarrage rend la main
        executerJobs();

        assertThat(pi).isWaitingAt("Gateway_AttenteLivraison").isWaitingFor("LivraisonConfirmee").hasNotPassed("Task_ValiderCommande");
        assertThat(pi).variables().containsEntry("commandeId", 7).containsEntry("transactionId", "PAY-1")
                .containsEntry("numeroSuivi", "TRK-1").containsEntry("statutCommande", "EXPEDIEE");

        livraisonConfirmee();
        assertThat(pi).isEnded().hasPassed("Task_MarquerLivree").hasPassedInOrder(
                "Task_VerifierDisponibilite", "Task_CreerCommande", "Task_DebiterPaiement", "Task_ConfirmerCommande",
                "Task_PlanifierLivraison", "Task_MarquerExpediee", "Task_NotifierExpedition",
                "Event_LivraisonConfirmee", "Task_MarquerLivree", "Task_NotifierLivraison", "EndEvent_CommandeLivree");
        assertEquals(List.of(
                "UniShop GET produit 2",
                "UniShop POST commande",
                "Paiement CMD-7 99.8",
                "UniShop PATCH commande 7 VALIDEE",
                "Livraison planifiée 7",
                "UniShop PATCH commande 7 EXPEDIEE",
                "Notification Commande expédiée",
                "UniShop PATCH commande 7 LIVREE",
                "Notification Commande livrée"), services.journal);
    }

    @Test
    @DisplayName("Montant > seuil : tâche humaine pour le groupe « gestionnaires », puis approbation")
    void validationApprouvee() {
        ProcessInstance pi = demarrer("[{\"produitId\":1,\"quantite\":1}]", "CARTE_OK");
        executerJobs();
        assertThat(pi).isWaitingAt("Task_ValiderCommande");
        assertThat(task()).hasCandidateGroup("gestionnaires");
        assertTrue(task().getDescription().contains("1899"), task().getDescription());

        complete(task(), withVariables("approuve", true, "commentaireValidation", "Client connu"));
        executerJobs();
        assertThat(pi).isWaitingAt("Gateway_AttenteLivraison").hasPassed("Task_ConfirmerCommande");
    }

    @Test
    @DisplayName("Refus du gestionnaire : compensation = remboursement PUIS annulation de la commande")
    void validationRefuseeCompense() {
        ProcessInstance pi = demarrer("[{\"produitId\":1,\"quantite\":1}]", "CARTE_OK");
        executerJobs();
        complete(task(), withVariables("approuve", false, "commentaireValidation", "Adresse suspecte"));

        assertThat(pi).isEnded().hasPassed("Task_RembourserPaiement", "Task_AnnulerCommande", "EndEvent_RefusValidation")
                .hasNotPassed("Task_ConfirmerCommande");
        List<String> fin = services.journal.subList(3, services.journal.size());
        assertEquals(3, fin.size(), fin.toString());
        assertTrue(fin.containsAll(List.of("Remboursement PAY-1", "UniShop annulation commande 7")), fin.toString());
        assertEquals("Notification Commande annulée", fin.get(2), "le client n'est prévenu qu'après la compensation");
    }

    @Test
    @DisplayName("Paiement refusé : erreur BPMN, la commande est annulée (rien à rembourser)")
    void paiementRefuse() {
        ProcessInstance pi = demarrer("[{\"produitId\":2,\"quantite\":1}]", "CARTE_REFUSEE");
        executerJobs();
        assertThat(pi).isEnded().hasPassed("Event_PaiementRefuse", "Task_AnnulerCommande", "EndEvent_RefusPaiement")
                .hasNotPassed("Task_RembourserPaiement", "Task_ConfirmerCommande");
        assertThat(pi).variables().containsEntry("statutCommande", "ANNULEE");
        assertTrue(services.journal.contains("UniShop annulation commande 7"));
    }

    @Test
    @DisplayName("Stock insuffisant au contrôle : aucune commande créée, client informé")
    void ruptureDeStock() {
        ProcessInstance pi = demarrer("[{\"produitId\":4,\"quantite\":5}]", "CARTE_OK");
        executerJobs();
        assertThat(pi).isEnded().hasPassed("Task_NotifierRuptureStock", "EndEvent_RefusStock").hasNotPassed("Task_CreerCommande");
        assertThat(pi).variables().containsEntry("disponible", false);
        assertEquals(List.of("UniShop GET produit 4", "Notification Commande impossible"), services.journal);
    }

    @Test
    @DisplayName("Stock pris entre le contrôle et la création (409) : erreur BPMN interceptée en bordure")
    void stockPrisEntreTemps() {
        services.stockPrisEntreTemps = true;
        ProcessInstance pi = demarrer("[{\"produitId\":2,\"quantite\":1}]", "CARTE_OK");
        executerJobs();
        assertThat(pi).isEnded().hasPassed("Event_StockConflit", "EndEvent_RefusStock").hasNotPassed("Task_DebiterPaiement");
    }

    @Test
    @DisplayName("Livraison non confirmée dans le délai : la minuterie l'emporte (passerelle événementielle)")
    void livraisonEnRetard() {
        ProcessInstance pi = demarrer("[{\"produitId\":2,\"quantite\":1}]", "CARTE_OK");
        executerJobs();
        Job minuterie = managementService().createJobQuery().timers().singleResult();
        managementService().executeJob(minuterie.getId()); // on « avance l'horloge »
        assertThat(pi).isEnded().hasPassed("Event_DelaiDepasse", "Task_NotifierRetard", "EndEvent_LivraisonEnRetard")
                .hasNotPassed("Task_MarquerLivree");
    }

    @Test
    @DisplayName("UniShop injoignable : pas d'erreur métier mais un job en échec, retenté puis en incident")
    void panneTechnique() {
        services.uniShopEnPanne = true;
        ProcessInstance pi = demarrer("[{\"produitId\":2,\"quantite\":1}]", "CARTE_OK");
        Job job = managementService().createJobQuery().singleResult();
        assertThatThrownBy(() -> managementService().executeJob(job.getId()))
                .satisfies(e -> assertTrue(chaineDesCauses(e).contains("injoignable"), chaineDesCauses(e)));
        Job apres = managementService().createJobQuery().singleResult();
        assertTrue(apres.getRetries() < 3, "une tentative a été consommée");
        assertThat(pi).isWaitingAt("Task_VerifierDisponibilite").hasNotPassed("Task_CreerCommande");
    }

    @Test
    @DisplayName("Service Notification en panne : dégradation maîtrisée, la commande va au bout")
    void notificationEnPanne() {
        services.notificationEnPanne = true;
        ProcessInstance pi = demarrer("[{\"produitId\":2,\"quantite\":1}]", "CARTE_OK");
        executerJobs();
        livraisonConfirmee();
        assertThat(pi).isEnded().hasPassed("EndEvent_CommandeLivree");
        assertThat(pi).variables().containsEntry("notificationEchouee", "LIVRAISON");
    }
}
