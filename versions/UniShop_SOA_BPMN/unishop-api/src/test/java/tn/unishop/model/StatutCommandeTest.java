package tn.unishop.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Cycle de vie d'une commande")
class StatutCommandeTest {

    @Test
    @DisplayName("Une commande en attente peut être validée ou annulée")
    void enAttente() {
        assertTrue(StatutCommande.EN_ATTENTE.peutPasserA(StatutCommande.VALIDEE));
        assertTrue(StatutCommande.EN_ATTENTE.peutPasserA(StatutCommande.ANNULEE));
        assertFalse(StatutCommande.EN_ATTENTE.peutPasserA(StatutCommande.LIVREE));
    }

    @Test
    @DisplayName("Une commande expédiée ne peut plus être annulée")
    void expediee() {
        assertTrue(StatutCommande.EXPEDIEE.peutPasserA(StatutCommande.LIVREE));
        assertFalse(StatutCommande.EXPEDIEE.peutPasserA(StatutCommande.ANNULEE));
    }

    @Test
    @DisplayName("Les statuts LIVREE et ANNULEE sont terminaux")
    void terminaux() {
        for (StatutCommande cible : StatutCommande.values()) {
            assertFalse(StatutCommande.LIVREE.peutPasserA(cible));
            assertFalse(StatutCommande.ANNULEE.peutPasserA(cible));
        }
        assertFalse(StatutCommande.EN_ATTENTE.peutPasserA(null));
    }
}
