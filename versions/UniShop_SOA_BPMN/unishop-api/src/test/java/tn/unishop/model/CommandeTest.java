package tn.unishop.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Modèle métier : Commande et Produit")
class CommandeTest {

    @Test
    @DisplayName("Le total est la somme des sous-totaux, sans erreur d'arrondi")
    void calculerTotal() {
        Commande commande = new Commande();
        commande.setLignes(List.of(
                new LigneCommande(1, "Souris", 3, new BigDecimal("49.90")),
                new LigneCommande(2, "Clavier", 1, new BigDecimal("69.00"))));
        assertEquals(0, new BigDecimal("218.70").compareTo(commande.calculerTotal()));
    }

    @Test
    @DisplayName("Une commande sans ligne a un total nul")
    void totalVide() {
        assertEquals(0, BigDecimal.ZERO.compareTo(new Commande().calculerTotal()));
    }

    @Test
    @DisplayName("Disponibilité d'un produit selon son stock")
    void disponibilite() {
        Produit p = new Produit(1, "Souris", null, BigDecimal.TEN, "Accessoires", 5);
        assertTrue(p.estDisponible(5));
        assertFalse(p.estDisponible(6));
        assertFalse(p.estDisponible(0));
    }
}
