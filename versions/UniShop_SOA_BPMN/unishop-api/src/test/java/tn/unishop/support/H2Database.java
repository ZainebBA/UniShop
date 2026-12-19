package tn.unishop.support;

import tn.unishop.config.ConnectionFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

/** Base H2 en mémoire (compatibilité MySQL, comparaisons insensibles à la casse comme utf8mb4_unicode_ci) réinitialisée à la demande avec le schéma de test. */
public final class H2Database implements ConnectionFactory {
    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private final String url;

    public H2Database() {
        this.url = "jdbc:h2:mem:unishop" + COMPTEUR.incrementAndGet() + ";MODE=MySQL;IGNORECASE=TRUE;DB_CLOSE_DELAY=-1";
        reinitialiser();
    }

    @Override
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, "sa", "");
    }

    /** Recrée les tables et recharge les 4 produits de démonstration. */
    public void reinitialiser() {
        executer("RUNSCRIPT FROM 'classpath:/schema-h2.sql' CHARSET 'UTF-8'");
    }

    public int compter(String table) {
        try (Connection c = getConnection(); Statement st = c.createStatement();
             var rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public int stock(int produitId) {
        try (Connection c = getConnection(); Statement st = c.createStatement();
             var rs = st.executeQuery("SELECT stock FROM Produit WHERE id = " + produitId)) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private void executer(String sql) {
        try (Connection c = getConnection(); Statement st = c.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("Initialisation H2 impossible : " + e.getMessage(), e);
        }
    }
}
