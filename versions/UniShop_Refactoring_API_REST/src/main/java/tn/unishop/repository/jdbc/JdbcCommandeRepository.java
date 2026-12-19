package tn.unishop.repository.jdbc;

import tn.unishop.model.Client;
import tn.unishop.model.Commande;
import tn.unishop.model.LigneCommande;
import tn.unishop.model.StatutCommande;
import tn.unishop.repository.CommandeRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Implémentation JDBC de {@link CommandeRepository}. */
public class JdbcCommandeRepository implements CommandeRepository {
    private static final String SELECT_COMMANDE =
            "SELECT c.id, c.date_commande, c.statut, c.montant_total, "
          + "cl.id AS client_id, cl.nom AS client_nom, cl.email AS client_email "
          + "FROM Commande c JOIN Client cl ON cl.id = c.client_id";

    private final JdbcTransactionManager jdbc;

    public JdbcCommandeRepository(JdbcTransactionManager jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int save(Commande commande) {
        return jdbc.withConnection(c -> {
            int id;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO Commande(client_id, statut, montant_total) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, commande.getClient().getId());
                ps.setString(2, commande.getStatut().name());
                ps.setBigDecimal(3, commande.getMontantTotal());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Identifiant commande non généré.");
                    id = keys.getInt(1);
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO LigneCommande(commande_id, produit_id, quantite, prix_unitaire) VALUES (?, ?, ?, ?)")) {
                for (LigneCommande ligne : commande.getLignes()) {
                    ps.setInt(1, id);
                    ps.setInt(2, ligne.getProduitId());
                    ps.setInt(3, ligne.getQuantite());
                    ps.setBigDecimal(4, ligne.getPrixUnitaire());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            commande.setId(id);
            return id;
        });
    }

    @Override
    public Optional<Commande> findById(int id) {
        return jdbc.withConnection(c -> {
            List<Commande> commandes = lireCommandes(c, SELECT_COMMANDE + " WHERE c.id = ?", id);
            return commandes.stream().findFirst();
        });
    }

    @Override
    public List<Commande> findAll() {
        return jdbc.withConnection(c -> lireCommandes(c, SELECT_COMMANDE + " ORDER BY c.id DESC", null));
    }

    @Override
    public List<Commande> findByClientEmail(String email) {
        return jdbc.withConnection(c -> lireCommandes(c,
                SELECT_COMMANDE + " WHERE LOWER(cl.email) = LOWER(?) ORDER BY c.id DESC", email));
    }

    @Override
    public boolean updateStatut(int id, StatutCommande statut) {
        return jdbc.withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE Commande SET statut = ? WHERE id = ?")) {
                ps.setString(1, statut.name());
                ps.setInt(2, id);
                return ps.executeUpdate() == 1;
            }
        });
    }

    // ----------------------------------------------------------------- lecture

    private List<Commande> lireCommandes(Connection c, String sql, Object parametre) throws SQLException {
        Map<Integer, Commande> parId = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (parametre != null) ps.setObject(1, parametre);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Commande commande = mapCommande(rs);
                    parId.put(commande.getId(), commande);
                }
            }
        }
        chargerLignes(c, parId);
        return new ArrayList<>(parId.values());
    }

    /** Charge les lignes de toutes les commandes en UNE requête (évite le problème N+1). */
    private void chargerLignes(Connection c, Map<Integer, Commande> parId) throws SQLException {
        if (parId.isEmpty()) return;
        String marqueurs = String.join(",", Collections.nCopies(parId.size(), "?"));
        String sql = "SELECT lc.commande_id, lc.produit_id, p.nom, lc.quantite, lc.prix_unitaire "
                   + "FROM LigneCommande lc JOIN Produit p ON p.id = lc.produit_id "
                   + "WHERE lc.commande_id IN (" + marqueurs + ") ORDER BY lc.commande_id, p.nom";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            for (Integer id : parId.keySet()) ps.setInt(i++, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    parId.get(rs.getInt("commande_id")).getLignes().add(new LigneCommande(
                            rs.getInt("produit_id"), rs.getString("nom"),
                            rs.getInt("quantite"), rs.getBigDecimal("prix_unitaire")));
                }
            }
        }
    }

    private static Commande mapCommande(ResultSet rs) throws SQLException {
        Commande commande = new Commande();
        commande.setId(rs.getInt("id"));
        Timestamp date = rs.getTimestamp("date_commande");
        commande.setDateCommande(date == null ? null : date.toLocalDateTime());
        commande.setStatut(StatutCommande.valueOf(rs.getString("statut")));
        commande.setMontantTotal(rs.getBigDecimal("montant_total"));
        commande.setClient(new Client(rs.getInt("client_id"), rs.getString("client_nom"), rs.getString("client_email")));
        return commande;
    }
}
