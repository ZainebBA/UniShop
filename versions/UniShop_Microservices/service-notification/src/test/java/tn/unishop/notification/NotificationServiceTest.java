package tn.unishop.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import tn.unishop.notification.evenement.EcouteurEvenements;
import tn.unishop.notification.service.NotificationService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@DisplayName("Service Notification — consommation des événements")
class NotificationServiceTest {
    @Autowired EcouteurEvenements ecouteur;
    @Autowired NotificationService service;
    @Autowired ObjectMapper json;

    private static String evenement(String id, String type, String donnees) {
        return "{\"id\":\"" + id + "\",\"type\":\"" + type + "\",\"date\":\"2026-12-18T10:00:00Z\",\"source\":\"service-commande\","
                + "\"correlationId\":\"c-1\",\"donnees\":" + donnees + "}";
    }

    @Test
    @DisplayName("CommandeCreee → message au client ; même événement redélivré → ignoré")
    void commandeCreee() throws Exception {
        String e = evenement("e1", "CommandeCreee", "{\"numero\":\"CMD-1\",\"clientNom\":\"Amira\",\"clientEmail\":\"amira@exemple.tn\","
                + "\"montantTotal\":218.70,\"lignes\":[{},{}],\"champFutur\":true}");
        ecouteur.surEvenementCommande(e);
        ecouteur.surEvenementCommande(e);
        var liste = service.lister("amira@exemple.tn");
        assertThat(liste).hasSize(1);
        assertThat(liste.get(0).getSujet()).isEqualTo("Commande CMD-1 enregistrée");
        assertThat(liste.get(0).getMessage()).contains("218.7").contains("2 article(s)");
    }

    @Test
    @DisplayName("StockFaible → alerte à l'administrateur ; type inconnu → ignoré sans erreur")
    void stockFaibleEtTypeInconnu() throws Exception {
        ecouteur.surEvenementCatalogue(evenement("e2", "StockFaible", "{\"produitId\":5,\"nom\":\"Écran\",\"stock\":3,\"seuil\":5}"));
        ecouteur.surEvenementCatalogue(evenement("e3", "PrixModifie", "{\"produitId\":5}"));
        assertThat(service.lister(null)).hasSize(1);
        assertThat(service.lister("stock@unishop.tn").get(0).getMessage()).contains("3 unité(s)");
    }
}
