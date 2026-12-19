package tn.unishop.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tn.unishop.dto.ProduitRequest;
import tn.unishop.exception.BusinessRuleException;
import tn.unishop.exception.ResourceNotFoundException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Produit;
import tn.unishop.support.ImmediateTransactionManager;
import tn.unishop.support.InMemoryProduitRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ProduitService (tests unitaires, dépôt en mémoire)")
class ProduitServiceTest {
    private InMemoryProduitRepository depot;
    private ProduitService service;

    @BeforeEach
    void initialiser() {
        depot = new InMemoryProduitRepository();
        depot.ajouter("Souris sans fil", "Accessoires", "49.90", 40);
        depot.ajouter("Casque audio", "Audio", "119.50", 18);
        service = new ProduitService(depot, new ImmediateTransactionManager());
    }

    @Test
    @DisplayName("Un terme de recherche vide renvoie tout le catalogue")
    void rechercheVide() {
        assertEquals(2, service.rechercher("  ").size());
        assertEquals(2, service.rechercher(null).size());
    }

    @Test
    @DisplayName("La recherche porte sur le nom et la catégorie")
    void recherche() {
        assertEquals("Casque audio", service.rechercher("AUDIO").get(0).getNom());
        assertEquals(1, service.rechercher("souris").size());
    }

    @Test
    @DisplayName("Un produit inexistant lève ResourceNotFoundException")
    void introuvable() {
        assertThrows(ResourceNotFoundException.class, () -> service.obtenir(99));
    }

    @Test
    @DisplayName("Création : les champs texte sont nettoyés et le stock vaut 0 par défaut")
    void creation() {
        Produit p = service.creer(new ProduitRequest("  Webcam HD ", null, new BigDecimal("89.00"), " Vidéo ", null));
        assertNotNull(p.getId());
        assertEquals("Webcam HD", p.getNom());
        assertEquals("Vidéo", p.getCategorie());
        assertEquals(0, p.getStock());
    }

    @Test
    @DisplayName("Création : toutes les erreurs de validation sont renvoyées ensemble")
    void creationInvalide() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.creer(new ProduitRequest("", null, new BigDecimal("-1"), null, -3)));
        assertEquals(List.of("nom", "categorie", "prix", "stock"), List.copyOf(e.getErreurs().keySet()));
    }

    @Test
    @DisplayName("Modification d'un produit existant ou inexistant")
    void modification() {
        Produit modifie = service.modifier(1, new ProduitRequest("Souris ergonomique", "", new BigDecimal("59.90"), "Accessoires", 10));
        assertEquals("Souris ergonomique", service.obtenir(1).getNom());
        assertEquals(10, modifie.getStock());
        assertThrows(ResourceNotFoundException.class,
                () -> service.modifier(42, new ProduitRequest("X", null, BigDecimal.ONE, "Y", 1)));
    }

    @Test
    @DisplayName("Suppression : interdite si le produit figure dans une commande")
    void suppression() {
        depot.marquerCommeReference(1);
        assertThrows(BusinessRuleException.class, () -> service.supprimer(1));
        service.supprimer(2);
        assertThrows(ResourceNotFoundException.class, () -> service.obtenir(2));
        assertThrows(ResourceNotFoundException.class, () -> service.supprimer(2));
    }

    @Test
    @DisplayName("Liste des catégories distinctes et triées")
    void categories() {
        assertEquals(List.of("Accessoires", "Audio"), service.listerCategories());
        assertTrue(service.listerParCategorie("Audio").stream().allMatch(p -> p.getCategorie().equals("Audio")));
    }
}
