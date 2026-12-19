package tn.unishop.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Implémentation simple basée sur DriverManager (un pool type HikariCP pourra la remplacer sans autre changement). */
public class DriverManagerConnectionFactory implements ConnectionFactory {
    private final DatabaseConfig config;

    public DriverManagerConnectionFactory(DatabaseConfig config) {
        this.config = config;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(config.url(), config.user(), config.password());
    }
}
