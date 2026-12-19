package tn.unishop.repository.jdbc;

import tn.unishop.config.ConnectionFactory;
import tn.unishop.exception.DataAccessException;
import tn.unishop.repository.TransactionManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Gestion des connexions et des transactions JDBC.
 * <ul>
 *   <li>Hors transaction : chaque opération ouvre puis ferme sa propre connexion.</li>
 *   <li>Dans {@link #executeInTransaction} : une connexion unique est liée au thread courant
 *       (ThreadLocal) et partagée par tous les repositories ; commit à la fin, rollback
 *       sur toute exception.</li>
 * </ul>
 * Cela remplace le code transactionnel qui était écrit à la main dans CommandeDAO.
 */
public class JdbcTransactionManager implements TransactionManager {
    private final ConnectionFactory connectionFactory;
    private final ThreadLocal<Connection> connectionCourante = new ThreadLocal<>();

    public JdbcTransactionManager(ConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public <T> T executeInTransaction(Supplier<T> travail) {
        if (connectionCourante.get() != null) {
            return travail.get(); // transaction déjà ouverte : on la rejoint
        }
        Connection connection = ouvrir();
        connectionCourante.set(connection);
        try {
            connection.setAutoCommit(false);
            T resultat = travail.get();
            connection.commit();
            return resultat;
        } catch (SQLException e) {
            annuler(connection, e);
            throw new DataAccessException("Erreur lors de la transaction.", e);
        } catch (RuntimeException | Error e) {
            annuler(connection, e);
            throw e;
        } finally {
            connectionCourante.remove();
            fermer(connection);
        }
    }

    /** Exécute un traitement JDBC avec la connexion de la transaction courante, ou une connexion dédiée. */
    public <T> T withConnection(SqlFunction<T> traitement) {
        Connection courante = connectionCourante.get();
        try {
            if (courante != null) {
                return traitement.apply(courante);
            }
            try (Connection connection = connectionFactory.getConnection()) {
                return traitement.apply(connection);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Erreur d'accès à la base de données : " + e.getMessage(), e);
        }
    }

    private Connection ouvrir() {
        try {
            return connectionFactory.getConnection();
        } catch (SQLException e) {
            throw new DataAccessException("Connexion à la base de données impossible.", e);
        }
    }

    private static void annuler(Connection connection, Throwable cause) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }

    private static void fermer(Connection connection) {
        try {
            connection.setAutoCommit(true);
            connection.close();
        } catch (SQLException ignored) {
            // la connexion est perdue de toute façon
        }
    }
}
