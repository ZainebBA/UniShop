package tn.unishop.config;

import java.sql.Connection;
import java.sql.SQLException;

/** Fournit des connexions JDBC. Permet de brancher MySQL en production et H2 dans les tests. */
@FunctionalInterface
public interface ConnectionFactory {
    Connection getConnection() throws SQLException;
}
