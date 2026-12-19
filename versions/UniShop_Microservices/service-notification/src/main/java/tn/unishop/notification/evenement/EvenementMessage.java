package tn.unishop.notification.evenement;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

/**
 * Enveloppe commune des événements échangés sur le bus (contrat JSON, pas de classe partagée) :
 * <pre>{ "id": "uuid", "type": "CommandeCreee", "date": "...", "source": "service-commande",
 *   "correlationId": "...", "donnees": { ... } }</pre>
 * Le type est aussi posé en propriété JMS « type » pour permettre le filtrage par sélecteur.
 */
public record EvenementMessage(String id, String type, Instant date, String source, String correlationId, JsonNode donnees) { }
