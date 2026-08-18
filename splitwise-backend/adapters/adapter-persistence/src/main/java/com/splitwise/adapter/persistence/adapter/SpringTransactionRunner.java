package com.splitwise.adapter.persistence.adapter;

import com.splitwise.application.port.out.system.TransactionRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * Implementazione del confine transazionale dichiarato dai casi d'uso.
 * <p>
 * E' il pezzo che permette al modulo application di restare senza Spring: la transazione la
 * decide il caso d'uso, la realizza l'infrastruttura.
 */
@Component
public class SpringTransactionRunner implements TransactionRunner {

    private final TransactionTemplate transactionTemplate;

    public SpringTransactionRunner(PlatformTransactionManager transactionManager) {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return transactionTemplate.execute(status -> work.get());
    }
}
