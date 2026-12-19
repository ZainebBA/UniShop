package tn.unishop.repository.jdbc;

import tn.unishop.model.Produit;
import tn.unishop.repository.ProduitRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implémentation JDBC de {@link ProduitRepository}. Contient uniquement du SQL, aucune règle métier. */
public class JdbcProduitRepository implements ProduitRepository {
    private static final String SELECT = "SELECT id, nom, description, prix, categorie, stock FROM Produit";

    private final JdbcTransactionManager jdbc;

    public JdbcProduitRepository(JdbcTransactionManager jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Produit> findAll() {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + " ORDER BY nom")) {
                return lireListe(ps);
            }
        });
    }

    @Override
    public List<Produit> search(String terme) {
        String motif = "%" + echapperLike(terme == null ? "" : terme.trim()) + "%";
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    SELECT + " WHERE nom LIKE ? ESCAPE '!' OR categorie LIKE ? ESCAPE '!' ORDER BY nom")) {
                ps.setString(1, motif);
                ps.setString(2, motif);
                return lireListe(ps);
            }
        });
    }

    @Override
    public List<Produit> findByCategorie(String categorie) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + " WHERE categorie = ? ORDER BY nom")) {
                ps.setString(1, categorie);
                return lireListe(ps);
            }
        });
    }

    @Override
    public List<String> findCategories() {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT DISTINCT categorie FROM Produit ORDER BY categorie");
                 ResultSet rs = ps.executeQuery()) {
                List<String> categories = new ArrayList<>();
                while (rs.next()) categories.add(rs.getString(1));
                return categories;
            }
        });
    }

    @Override
    public Optional<Produit> findById(int id) {
        return trouver(SELECT + " WHERE id = ?", id);
    }

    @Override
    public Optional<Produit> findByIdForUpdate(int id) {
        return trouver(SELECT + " WHERE id = ? FOR UPDATE", id);
    }

    @Override
    public Produit save(Produit produit) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO Produit(nom, description, prix, categorie, stock) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                remplir(ps, produit);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Identifiant produit non généré.");
                    produit.setId(keys.getInt(1));
                }
                return produit;
            }
        });
    }

    @Override
    public boolean update(Produit produit) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE Produit SET nom = ?, description = ?, prix = ?, categorie = ?, stock = ? WHERE id = ?")) {
                remplir(ps, produit);
                ps.setInt(6, produit.getId());
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean deleteById(int id) {
        return executerMiseAJour("DELETE FROM Produit WHERE id = ?", id) == 1;
    }

    @Override
    public boolean isReferencedByCommande(int id) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM LigneCommande WHERE produit_id = ? LIMIT 1")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public boolean decrementerStock(int id, int quantite) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE Produit SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
                ps.setInt(1, quantite);
                ps.setInt(2, id);
                ps.setInt(3, quantite);
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public void incrementerStock(int id, int quantite) {
        jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE Produit SET stock = stock + ? WHERE id = ?")) {
                ps.setInt(1, quantite);
                ps.setInt(2, id);
                return ps.executeUpdate();
            }
        });
    }

    // ----------------------------------------------------------------- utilitaires

    private Optional<Produit> trouver(String sql, int id) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    private int executerMiseAJour(String sql, int id) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, id);
                return ps.executeUpdate();
            }
        });
    }

    private static List<Produit> lireListe(PreparedStatement ps) throws SQLException {
        List<Produit> produits = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) produits.add(map(rs));
        }
        return produits;
    }

    private static void remplir(PreparedStatement ps, Produit p) throws SQLException {
        ps.setString(1, p.getNom());
        ps.setString(2, p.getDescription());
        ps.setBigDecimal(3, p.getPrix());
        ps.setString(4, p.getCategorie());
        ps.setInt(5, p.getStock());
    }

    private static Produit map(ResultSet rs) throws SQLException {
        return new Produit(rs.getInt("id"), rs.getString("nom"), rs.getString("description"),
                rs.getBigDecimal("prix"), rs.getString("categorie"), rs.getInt("stock"));
    }

    /** Neutralise les caractères spéciaux de LIKE pour qu'une recherche « 100% » reste littérale. */
    static String echapperLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
