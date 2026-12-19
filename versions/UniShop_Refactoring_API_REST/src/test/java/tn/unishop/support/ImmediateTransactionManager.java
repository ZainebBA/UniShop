package tn.unishop.support;

import tn.unishop.repository.TransactionManager;

import java.util.function.Supplier;

/** Gestionnaire de transaction factice pour les tests unitaires : exécute et compte les appels. */
public class ImmediateTransactionManager implements TransactionManager {
    private int transactions;

    @Override
    public <T> T executeInTransaction(Supplier<T> travail) {
        transactions++;
        return travail.get();
    }

    public int nombreDeTransactions() { return transactions; }
}
