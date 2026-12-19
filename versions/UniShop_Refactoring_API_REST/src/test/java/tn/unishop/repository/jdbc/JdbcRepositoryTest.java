package tn.unishop.repository.jdbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tn.unishop.dto.ClientRequest;
import tn.unishop.dto.CommandeRequest;
import tn.unishop.dto.LigneRequest;
import tn.unishop.exception.StockInsuffisantException;
import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneCommande;
import tn.unishop.model.Produit;
import tn.unishop.model.StatutCommande;
import tn.unishop.service.CommandeService;
import tn.unishop.support.H2Database;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests d'intégration de la couche JDBC sur une base H2 en mémoire (mode MySQL). */
@DisplayName("Repositories JDBC + transactions (H2 en mémoire)")
class JdbcRepositoryTest {
    private H2Database base;
    private JdbcTransactionManager jdbc;
    private JdbcProduitRepository produits;
    private JdbcClientRepository clients;
    private JdbcCommandeRepository commandes;

    @BeforeEach
    void initialiser() {
        base = new H2Database();
        jdbc = new JdbcTransactionManager(base);
        produits = new JdbcProduitRepository(jdbc);
        clients = new JdbcClientRepository(jdbc);
        commandes = new JdbcCommandeRepository(jdbc);
    }

    @Test
    @DisplayName("findAll renvoie les 4 produits triés par nom")
    void findAll() {
        List<Produit> liste = produits.findAll();
        assertEquals(4, liste.size());
        assertEquals("Casque audio", liste.get(0).getNom());
        assertEquals(0, new BigDecimal("119.50").compareTo(liste.get(0).getPrix()));
    }

    @Test
    @DisplayName("search cherche dans le nom et la catégorie, et neutralise les jokers LIKE")
    void search() {
        assertEquals(2, produits.search("accessoires").size());
        assertEquals(List.of("Clavier USB"), produits.search("clavier").stream().map(Produit::getNom).toList());
        assertTrue(produits.search("%").isEmpty(), "« % » doit être recherché littéralement");
        assertEquals("a!%b!_c!!", JdbcProduitRepository.echapperLike("a%b_c!"));
    }

    @Test
    @DisplayName("Catégories distinctes et filtre par catégorie")
    void categories() {
        assertEquals(List.of("Accessoires", "Audio", "Informatique"), produits.findCategories());
        assertEquals(2, produits.findByCategorie("Accessoires").size());
    }

    @Test
    @DisplayName("CRUD produit : création, lecture, modification, suppression")
    void crud() {
        Produit p = produits.save(new Produit(null, "Clé USB 64 Go", "Clé rapide", new BigDecimal("35.50"), "Stockage", 30));
        assertNotNull(p.getId());
        assertEquals("Clé USB 64 Go", produits.findById(p.getId()).orElseThrow().getNom());

        p.setStock(10);
        assertTrue(produits.update(p));
        assertEquals(10, produits.findById(p.getId()).orElseThrow().getStock());

        assertTrue(produits.deleteById(p.getId()));
        assertTrue(produits.findById(p.getId()).isEmpty());
        assertFalse(produits.deleteById(p.getId()));
    }

    @Test
    @DisplayName("decrementerStock refuse de passer sous zéro")
    void decrementerStock() {
        assertTrue(produits.decrementerStock(3, 25));
        assertEquals(0, base.stock(3));
        assertFalse(produits.decrementerStock(3, 1));
        produits.incrementerStock(3, 5);
        assertEquals(5, base.stock(3));
    }

    @Test
    @DisplayName("Enregistrement et relecture d'une commande avec ses lignes et son client")
    void commandeAvecLignes() {
        Client client = clients.save(new Client(null, "Youssef", "youssef@exemple.tn"));
        Commande c = new Commande();
        c.setClient(client);
        c.setLignes(List.of(new LigneCommande(2, "Souris sans fil", 2, new BigDecimal("49.90")),
                            new LigneCommande(4, "Casque audio", 1, new BigDecimal("119.50"))));
        c.setMontantTotal(c.calculerTotal());
        int id = commandes.save(c);

        Commande relue = commandes.findById(id).orElseThrow();
        assertEquals("youssef@exemple.tn", relue.getClient().getEmail());
        assertEquals(StatutCommande.EN_ATTENTE, relue.getStatut());
        assertNotNull(relue.getDateCommande());
        assertEquals(2, relue.getLignes().size());
        assertEquals(0, new BigDecimal("219.30").compareTo(relue.getMontantTotal()));

        assertTrue(commandes.updateStatut(id, StatutCommande.VALIDEE));
        assertEquals(StatutCommande.VALIDEE, commandes.findById(id).orElseThrow().getStatut());
        assertEquals(1, commandes.findByClientEmail("YOUSSEF@exemple.tn").size());
        assertTrue(produits.isReferencedByCommande(2));
        assertFalse(produits.isReferencedByCommande(1));
    }

    @Test
    @DisplayName("Rollback : une exception dans la transaction annule toutes les écritures")
    void rollback() {
        assertThrows(IllegalStateException.class, () -> jdbc.executeInTransaction(() -> {
            produits.decrementerStock(1, 5);
            clients.save(new Client(null, "Temp", "temp@exemple.tn"));
            throw new IllegalStateException("panne simulée");
        }));
        assertEquals(12, base.stock(1));
        assertEquals(0, base.compter("Client"));
    }

    @Test
    @DisplayName("CommandeService sur JDBC : stock insuffisant sur la 2e ligne → rien n'est écrit")
    void commandeAtomique() {
        CommandeService service = new CommandeService(produits, clients, commandes, jdbc);
        CommandeRequest demande = new CommandeRequest(new ClientRequest("Sarra", "sarra@exemple.tn"),
                List.of(new LigneRequest(1, 2), new LigneRequest(4, 500)));

        assertThrows(StockInsuffisantException.class, () -> service.passerCommande(demande));
        assertEquals(12, base.stock(1));
        assertEquals(18, base.stock(4));
        assertEquals(0, base.compter("Commande"));
        assertEquals(0, base.compter("LigneCommande"));
        assertEquals(0, base.compter("Client"));
    }

    @Test
    @DisplayName("CommandeService sur JDBC : commande puis annulation restituant le stock")
    void commandePuisAnnulation() {
        CommandeService service = new CommandeService(produits, clients, commandes, jdbc);
        Commande c = service.passerCommande(new CommandeRequest(new ClientRequest("Sarra", "sarra@exemple.tn"),
                List.of(new LigneRequest(1, 2), new LigneRequest(4, 3))));
        assertEquals(10, base.stock(1));
        assertEquals(15, base.stock(4));
        assertEquals(2, c.getLignes().size());
        assertNotNull(c.getDateCommande());

        service.annuler(c.getId());
        assertEquals(12, base.stock(1));
        assertEquals(18, base.stock(4));
        assertEquals(StatutCommande.ANNULEE, commandes.findById(c.getId()).orElseThrow().getStatut());
    }
}
