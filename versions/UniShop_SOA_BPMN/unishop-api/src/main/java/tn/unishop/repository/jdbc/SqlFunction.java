package tn.unishop.repository.jdbc;

import java.sql.Connection;
import java.sql.SQLException;

/** Traitement JDBC pouvant lever une SQLException. */
@FunctionalInterface
public interface SqlFunction<T> {
    T apply(Connection connection) throws SQLException;
}
