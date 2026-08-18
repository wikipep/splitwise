package com.splitwise.application.port.out.system;

import java.util.function.Supplier;

/**
 * Confine transazionale esplicito.
 * <p>
 * E' la porta che permette al caso d'uso di decidere dove inizia e finisce la transazione senza
 * annotare le proprie classi con {@code @Transactional} - annotazione che trascinerebbe Spring
 * dentro il modulo application. L'implementazione usa il gestore transazioni del framework.
 */
public interface TransactionRunner {

    <T> T inTransaction(Supplier<T> work);

    default void inTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }
}
