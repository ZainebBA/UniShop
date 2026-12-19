package tn.unishop.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tn.unishop.dto.ClientRequest;
import tn.unishop.dto.CommandeRequest;
import tn.unishop.dto.LigneRequest;
import tn.unishop.exception.BusinessRuleException;
import tn.unishop.exception.ResourceNotFoundException;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Commande;
import tn.unishop.model.StatutCommande;
import tn.unishop.support.ImmediateTransactionManager;
import tn.unishop.support.InMemoryClientRepository;
import tn.unishop.support.InMemoryCommandeRepository;
import tn.unishop.support.InMemoryProduitRepository;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CommandeService (tests unitaires, dépôts en mémoire)")
class CommandeServiceTest {
    private InMemoryProduitRepository produits;
    private InMemoryClientRepository clients;
    private InMemoryCommandeRepository commandes;
    private ImmediateTransactionManager transactions;
    private CommandeService service;

    @BeforeEach
    void initialiser() {
        produits = new InMemoryProduitRepository();
        produits.ajouter("Souris sans fil", "Accessoires", "49.90", 40); // id 1
        produits.ajouter("Clavier USB", "Accessoires", "69.00", 2);      // id 2
        clients = new InMemoryClientRepository();
        commandes = new InMemoryCommandeRepository();
        transactions = new ImmediateTransactionManager();
        service = new CommandeService(produits, clients, commandes, transactions);
    }

    private static CommandeRequest demande(String email, LigneRequest... lignes) {
        return new CommandeRequest(new ClientRequest("Amira Ben Salah", email), Arrays.asList(lignes));
    }

    @Test
    @DisplayName("Commande multi-lignes : total calculé, stock décrémenté, une seule transaction")
    void commandeValide() {
        Commande c = service.passerCommande(demande("amira@exemple.tn",
                new LigneRequest(1, 3), new LigneRequest(2, 1)));

        assertNotNull(c.getId());
        assertEquals(StatutCommande.EN_ATTENTE, c.getStatut());
        assertEquals(2, c.getLignes().size());
        assertEquals(0, new BigDecimal("218.70").compareTo(c.getMontantTotal()));
        assertEquals(37, produits.stock(1));
        assertEquals(1, produits.stock(2));
        assertEquals(1, transactions.nombreDeTransactions());
    }

    @Test
    @DisplayName("Deux lignes sur le même produit sont fusionnées")
    void fusionDesLignes() {
        Commande c = service.passerCommande(demande("amira@exemple.tn",
                new LigneRequest(1, 2), new LigneRequest(1, 3)));
        assertEquals(1, c.getLignes().size());
        assertEquals(5, c.getLignes().get(0).getQuantite());
        assertEquals(35, produits.stock(1));
    }

    @Test
    @DisplayName("Stock insuffisant : aucune écriture (ni stock, ni client, ni commande)")
    void stockInsuffisant() {
        assertThrows(StockInsuffisantException.class, () -> service.passerCommande(demande("amira@exemple.tn",
                new LigneRequest(1, 1), new LigneRequest(2, 5))));
        assertEquals(40, produits.stock(1));
        assertEquals(2, produits.stock(2));
        assertEquals(0, clients.nombre());
        assertEquals(0, commandes.nombre());
    }

    @Test
    @DisplayName("Produit inexistant : ResourceNotFoundException")
    void produitInexistant() {
        assertThrows(ResourceNotFoundException.class,
                () -> service.passerCommande(demande("amira@exemple.tn", new LigneRequest(99, 1))));
        assertEquals(0, commandes.nombre());
    }

    @Test
    @DisplayName("Validation : e-mail, quantité et lignes")
    void validation() {
        ValidationException e = assertThrows(ValidationException.class, () -> service.passerCommande(
                new CommandeRequest(new ClientRequest(" ", "pas-un-email"), List.of(new LigneRequest(1, 0)))));
        assertTrue(e.getErreurs().containsKey("client.nom"));
        assertTrue(e.getErreurs().containsKey("client.email"));
        assertTrue(e.getErreurs().containsKey("lignes[0].quantite"));

        ValidationException sansLigne = assertThrows(ValidationException.class,
                () -> service.passerCommande(new CommandeRequest(new ClientRequest("A", "a@b.tn"), List.of())));
        assertTrue(sansLigne.getErreurs().containsKey("lignes"));

        assertThrows(ValidationException.class, () -> service.passerCommande(null));
        assertEquals(0, transactions.nombreDeTransactions(), "aucune transaction ouverte pour une requête invalide");
    }

    @Test
    @DisplayName("Un client existant (même e-mail) est réutilisé")
    void clientReutilise() {
        service.passerCommande(demande("amira@exemple.tn", new LigneRequest(1, 1)));
        service.passerCommande(demande("AMIRA@exemple.tn", new LigneRequest(1, 1)));
        assertEquals(1, clients.nombre());
        assertEquals(2, service.lister("amira@exemple.tn").size());
    }

    @Test
    @DisplayName("Annulation : le stock est restitué et la commande devient ANNULEE")
    void annulation() {
        Commande c = service.passerCommande(demande("amira@exemple.tn", new LigneRequest(1, 4)));
        assertEquals(36, produits.stock(1));

        Commande annulee = service.annuler(c.getId());
        assertEquals(StatutCommande.ANNULEE, annulee.getStatut());
        assertEquals(40, produits.stock(1));
        assertThrows(BusinessRuleException.class, () -> service.annuler(c.getId()), "double annulation interdite");
    }

    @Test
    @DisplayName("Changement de statut : transitions autorisées, interdites et valeurs inconnues")
    void changementStatut() {
        int id = service.passerCommande(demande("amira@exemple.tn", new LigneRequest(1, 1))).getId();
        assertEquals(StatutCommande.VALIDEE, service.changerStatut(id, "validee").getStatut());
        assertThrows(BusinessRuleException.class, () -> service.changerStatut(id, "LIVREE"));
        assertThrows(ValidationException.class, () -> service.changerStatut(id, "PERDUE"));
        assertThrows(ResourceNotFoundException.class, () -> service.changerStatut(999, "VALIDEE"));
    }
}
