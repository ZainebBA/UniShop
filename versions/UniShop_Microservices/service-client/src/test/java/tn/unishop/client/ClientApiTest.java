package tn.unishop.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.unishop.client.domaine.ClientRepository;
import tn.unishop.client.service.ClientService;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@DisplayName("Service Client — API REST et réaction aux événements")
class ClientApiTest {
    @Autowired MockMvc mvc;
    @Autowired ClientService service;
    @Autowired ClientRepository clients;

    @Test
    @DisplayName("Identification (API interne) : trouve ou inscrit, insensible à la casse de l'e-mail")
    void identification() throws Exception {
        String corps = "{\"nom\":\"Amira\",\"email\":\"Amira@Exemple.tn\"}";
        mvc.perform(post("/api/clients/identification").contentType(MediaType.APPLICATION_JSON).content(corps))
           .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1)).andExpect(jsonPath("$.email").value("amira@exemple.tn"));
        mvc.perform(post("/api/clients/identification").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nom\":\"A. Ben Salah\",\"email\":\"amira@exemple.tn\"}")).andExpect(jsonPath("$.id").value(1));
        assertThat(clients.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Inscription : 201, doublon → 409, e-mail invalide → 400")
    void inscription() throws Exception {
        mvc.perform(post("/api/clients").contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"Youssef\",\"email\":\"y@exemple.tn\"}"))
           .andExpect(status().isCreated());
        mvc.perform(post("/api/clients").contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"Youssef\",\"email\":\"y@exemple.tn\"}"))
           .andExpect(status().isConflict());
        mvc.perform(post("/api/clients").contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"\",\"email\":\"pas-un-email\"}"))
           .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.email").exists());
        mvc.perform(get("/api/clients/42")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Événements de commande : statistiques mises à jour, redélivrance ignorée")
    void statistiques() {
        Long id = service.identifier(new tn.unishop.client.api.ClientRequest("Amira", "amira@exemple.tn")).getId();
        service.appliquerEvenementCommande("e1", "CommandeCreee", id, new BigDecimal("218.70"));
        service.appliquerEvenementCommande("e1", "CommandeCreee", id, new BigDecimal("218.70"));
        service.appliquerEvenementCommande("e2", "CommandeCreee", id, new BigDecimal("100.00"));
        service.appliquerEvenementCommande("e3", "CommandeAnnulee", id, new BigDecimal("100.00"));
        var c = service.obtenir(id);
        assertThat(c.getNombreCommandes()).isEqualTo(1);
        assertThat(c.getMontantTotalAchats()).isEqualByComparingTo("218.70");
    }
}
