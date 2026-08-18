package com.splitwise.adapter.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.adapter.persistence.mapper.ExpensePersistenceMapper;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Configurazione dell'adapter di persistenza. Il modulo si autodichiara: bootstrap deve solo
 * importarlo, senza sapere dove vivono entita' e repository.
 */
@Configuration
@ComponentScan(basePackageClasses = PersistenceConfig.class)
@EntityScan(basePackageClasses = PersistenceConfig.class)
@EnableJpaRepositories(basePackageClasses = PersistenceConfig.class)
public class PersistenceConfig {

    @Bean
    public ExpensePersistenceMapper expensePersistenceMapper(ObjectMapper objectMapper) {
        return new ExpensePersistenceMapper(objectMapper);
    }
}
