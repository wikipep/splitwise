package com.splitwise;

import com.splitwise.adapter.notification.NotificationConfig;
import com.splitwise.adapter.persistence.PersistenceConfig;
import com.splitwise.adapter.rest.config.RestConfig;
import com.splitwise.config.SplitwiseProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto di composizione dell'applicazione.
 * <p>
 * E' l'unico modulo che conosce tutti gli altri: gli adapter vengono importati esplicitamente,
 * uno per uno. Non c'e' scansione globale del classpath, cosi' aggiungere o sostituire un adapter
 * e' una modifica visibile in un solo file invece che un effetto collaterale.
 */
@SpringBootApplication(scanBasePackageClasses = SplitwiseApplication.class)
@Import({RestConfig.class, PersistenceConfig.class, NotificationConfig.class})
@EnableConfigurationProperties(SplitwiseProperties.class)
@EnableScheduling
public class SplitwiseApplication {

    public static void main(String[] args) {
        SpringApplication.run(SplitwiseApplication.class, args);
    }
}
