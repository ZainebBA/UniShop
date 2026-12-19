package tn.unishop.repository;

import java.util.function.Supplier;

/**
 * Délimite une transaction métier. La couche service décide OÙ commence et finit
 * la transaction ; la couche JDBC décide COMMENT (commit / rollback).
 */
public interface TransactionManager {
    <T> T executeInTransaction(Supplier<T> travail);

    default void runInTransaction(Runnable travail) {
        executeInTransaction(() -> { travail.run(); return null; });
    }
}
