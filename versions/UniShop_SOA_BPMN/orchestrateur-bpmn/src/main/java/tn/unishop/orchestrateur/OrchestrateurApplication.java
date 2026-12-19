package tn.unishop.orchestrateur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Orchestrateur BPMN de UniShop.
 * <ul>
 *   <li>Moteur Camunda 7 embarqué : exécute {@code bpmn/processus-commande.bpmn}</li>
 *   <li>Cockpit / Tasklist / Admin : http://localhost:8081/camunda (demo / demo)</li>
 *   <li>API REST du moteur : http://localhost:8081/engine-rest</li>
 *   <li>Façade REST métier : http://localhost:8081/api/processus</li>
 * </ul>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class OrchestrateurApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrchestrateurApplication.class, args);
    }
}
