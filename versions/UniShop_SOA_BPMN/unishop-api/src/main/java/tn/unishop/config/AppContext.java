package tn.unishop.config;

import jakarta.servlet.ServletContext;
import tn.unishop.repository.ClientRepository;
import tn.unishop.repository.CommandeRepository;
import tn.unishop.repository.ProduitRepository;
import tn.unishop.repository.jdbc.JdbcClientRepository;
import tn.unishop.repository.jdbc.JdbcCommandeRepository;
import tn.unishop.repository.jdbc.JdbcProduitRepository;
import tn.unishop.repository.jdbc.JdbcTransactionManager;
import tn.unishop.service.CommandeService;
import tn.unishop.service.ProduitService;

/**
 * Racine de composition (injection de dépendances « à la main », sans framework).
 * C'est le SEUL endroit qui connaît les implémentations concrètes : les Servlets
 * ne font plus jamais « new ProduitDAO() ».
 */
public final class AppContext {
    public static final String ATTRIBUTE = AppContext.class.getName();

    private final JdbcTransactionManager transactionManager;
    private final ProduitService produitService;
    private final CommandeService commandeService;

    public AppContext(ConnectionFactory connectionFactory) {
        this.transactionManager = new JdbcTransactionManager(connectionFactory);
        ProduitRepository produits = new JdbcProduitRepository(transactionManager);
        ClientRepository clients = new JdbcClientRepository(transactionManager);
        CommandeRepository commandes = new JdbcCommandeRepository(transactionManager);
        this.produitService = new ProduitService(produits, transactionManager);
        this.commandeService = new CommandeService(produits, clients, commandes, transactionManager);
    }

    public ProduitService produitService() { return produitService; }
    public CommandeService commandeService() { return commandeService; }

    /** Vérification de santé : la base répond-elle ? */
    public boolean baseDeDonneesDisponible() {
        try {
            return transactionManager.withConnection(c -> c.isValid(2));
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static AppContext from(ServletContext servletContext) {
        Object ctx = servletContext.getAttribute(ATTRIBUTE);
        if (!(ctx instanceof AppContext appContext)) {
            throw new IllegalStateException("AppContext non initialisé : AppContextListener absent ?");
        }
        return appContext;
    }
}
