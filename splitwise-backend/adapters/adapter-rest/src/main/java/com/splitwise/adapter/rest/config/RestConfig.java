package com.splitwise.adapter.rest.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * Configurazione dell'adapter HTTP. Bootstrap importa questa classe e non deve sapere dove si
 * trovino controller, filtri e gestori di errore.
 */
@Configuration
@ComponentScan(basePackages = "com.splitwise.adapter.rest")
public class RestConfig {

    /**
     * Lo spec OpenAPI e' il contratto da cui viene generato il client dell'app mobile: tenerlo
     * pubblicato dall'applicazione stessa evita che diverga dal codice.
     */
    @Bean
    public OpenAPI splitwiseOpenApi() {
        final String scheme = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Splitwise API")
                        .version("v1")
                        .description("""
                                Gestione di spese condivise, saldi e rimborsi.

                                Convenzioni: gli importi viaggiano come oggetto {amount, currency} con
                                amount in formato stringa decimale; le scritture richiedono l'header
                                Idempotency-Key; gli aggiornamenti richiedono If-Match con la versione
                                ricevuta nell'ETag; gli errori seguono RFC 9457 (application/problem+json).
                                """))
                .components(new Components().addSecuritySchemes(scheme, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(scheme));
    }
}
