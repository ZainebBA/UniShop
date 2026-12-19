package tn.unishop.commande;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessageCreator;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.unishop.commande.domaine.CommandeRepository;
import tn.unishop.commande.domaine.EvenementSortant;
import tn.unishop.commande.domaine.EvenementSortantRepository;
import tn.unishop.commande.evenement.PublieurOutbox;
import tn.unishop.commande.integration.CatalogueClient;
import tn.unishop.commande.integration.CatalogueClient.LigneReservee;
import tn.unishop.commande.integration.CatalogueClient.Reservation;
import tn.unishop.commande.integration.ClientClient;
import tn.unishop.commande.integration.ClientClient.ClientInfo;
import tn.unishop.commande.web.ConflitException;
import tn.unishop.commande.web.ServiceIndisponibleException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Service Commande testé SEUL : les services Client et Catalogue sont simulés (doublures Mockito)
 * — c'est l'intérêt des contrats : chaque microservice se teste indépendamment des autres.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@DisplayName("Service Commande — saga, outbox, cycle de vie")
class CommandeApiTest {
    @Autowired MockMvc mvc;
    @Autowired CommandeRepository commandes;
    @Autowired EvenementSortantRepository outbox;
    @Autowired PublieurOutbox publieur;
    @MockBean CatalogueClient catalogue;
    @MockBean ClientClient clients;
    @MockBean JmsTemplate jms;

    private static final String COMMANDE = "{\"client\":{\"nom\":\"Amira\",\"email\":\"amira@exemple.tn\"},"
            + "\"lignes\":[{\"produitId\":2,\"quantite\":3},{\"produitId\":3,\"quantite\":1}]}";

    @BeforeEach
    void doublures() {
        when(clients.identifier(anyString(), anyString())).thenReturn(new ClientInfo(7L, "Amira", "amira@exemple.tn"));
        when(catalogue.reserver(anyString(), anyList())).thenAnswer(i -> new Reservation(i.getArgument(0), "ACTIVE",
                new BigDecimal("218.70"), List.of(new LigneReservee(2L, "Souris sans fil", 3, new BigDecimal("49.90")),
                                                  new LigneReservee(3L, "Clavier USB", 1, new BigDecimal("69.00")))));
    }

    private long creer() throws Exception {
        String json = mvc.perform(post("/api/commandes").contentType(MediaType.APPLICATION_JSON).content(COMMANDE))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.<Number>read(json, "$.id").longValue();
    }

    @Test
    @DisplayName("Création : client identifié, stock réservé, commande + événement CommandeCreee dans l'outbox")
    void creation() throws Exception {
        mvc.perform(post("/api/commandes").contentType(MediaType.APPLICATION_JSON).content(COMMANDE))
           .andExpect(status().isCreated())
           .andExpect(jsonPath("$.numero").value(org.hamcrest.Matchers.startsWith("CMD-")))
           .andExpect(jsonPath("$.clientId").value(7)).andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
           .andExpect(jsonPath("$.montantTotal").value(218.70)).andExpect(jsonPath("$.lignes[0].produitNom").value("Souris sans fil"));
        List<EvenementSortant> evenements = outbox.findAll();
        assertThat(evenements).hasSize(1);
        assertThat(evenements.get(0).getType()).isEqualTo("CommandeCreee");
        assertThat(evenements.get(0).getContenu()).contains("\"clientId\":7").contains("\"numero\":\"CMD-");
    }

    @Test
    @DisplayName("Stock insuffisant (409 du catalogue) → 409, ni commande ni événement")
    void stockInsuffisant() throws Exception {
        when(catalogue.reserver(anyString(), anyList()))
                .thenThrow(new ConflitException("Stock insuffisant.", Map.of("3", "Clavier USB : 0 disponible(s)")));
        mvc.perform(post("/api/commandes").contentType(MediaType.APPLICATION_JSON).content(COMMANDE))
           .andExpect(status().isConflict()).andExpect(jsonPath("$.details['3']").exists());
        assertThat(commandes.count()).isZero();
        assertThat(outbox.count()).isZero();
    }

    @Test
    @DisplayName("Catalogue injoignable → 503 et libération préventive de la réservation")
    void catalogueIndisponible() throws Exception {
        when(catalogue.reserver(anyString(), anyList())).thenThrow(new ServiceIndisponibleException("Service Catalogue indisponible", null));
        mvc.perform(post("/api/commandes").contentType(MediaType.APPLICATION_JSON).content(COMMANDE))
           .andExpect(status().isServiceUnavailable());
        verify(catalogue).libererSansEchec(anyString());
        assertThat(commandes.count()).isZero();
    }

    @Test
    @DisplayName("Données invalides → 400 sans appeler les autres services")
    void validation() throws Exception {
        mvc.perform(post("/api/commandes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"client\":{\"nom\":\"\",\"email\":\"x\"},\"lignes\":[]}"))
           .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details").exists());
        verify(clients, never()).identifier(anyString(), anyString());
    }

    @Test
    @DisplayName("Annulation : événement CommandeAnnulee (le stock sera restitué par le catalogue, de façon asynchrone)")
    void annulation() throws Exception {
        long id = creer();
        mvc.perform(post("/api/commandes/" + id + "/annulation")).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE"));
        assertThat(outbox.findAll()).extracting(EvenementSortant::getType).containsExactlyInAnyOrder("CommandeCreee", "CommandeAnnulee");
        verify(catalogue, never()).libererSansEchec(anyString());
        mvc.perform(post("/api/commandes/" + id + "/annulation")).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Transitions : EN_ATTENTE → VALIDEE autorisée ; → LIVREE refusée (409) ; statut inconnu (400)")
    void transitions() throws Exception {
        long id = creer();
        mvc.perform(patch("/api/commandes/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"statut\":\"VALIDEE\"}"))
           .andExpect(status().isOk());
        mvc.perform(patch("/api/commandes/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"statut\":\"LIVREE\"}"))
           .andExpect(status().isConflict());
        mvc.perform(patch("/api/commandes/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"statut\":\"PERDUE\"}"))
           .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Relais de l'outbox : envoi au topic unishop.commandes puis marquage « publié »")
    void relaisOutbox() throws Exception {
        creer();
        publieur.publier();
        verify(jms, atLeastOnce()).send(eq("unishop.commandes"), any(MessageCreator.class));
        assertThat(outbox.countByDatePublicationIsNull()).isZero();
    }
}
