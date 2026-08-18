package com.splitwise.adapter.rest.config;

import com.splitwise.adapter.rest.idempotency.IdempotencyFilter;
import com.splitwise.adapter.rest.security.JwtAuthenticationFilter;
import com.splitwise.application.port.out.security.AccessTokenVerifier;
import com.splitwise.application.port.out.system.IdempotencyStore;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AccessTokenVerifier tokenVerifier,
                                           IdempotencyStore idempotencyStore) throws Exception {
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(tokenVerifier);

        return http
                // API stateless con token bearer: niente sessione, quindi niente CSRF da proteggere.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, exception) ->
                                writeProblem(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "unauthorized", "Autenticazione richiesta"))
                        .accessDeniedHandler((request, response, exception) ->
                                writeProblem(response, HttpServletResponse.SC_FORBIDDEN,
                                        "forbidden", "Accesso negato")))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                // L'idempotenza si applica dopo l'autenticazione: la chiave e' valida per utente,
                // altrimenti due persone diverse potrebbero collidere sullo stesso valore.
                .addFilterAfter(new IdempotencyFilter(idempotencyStore), JwtAuthenticationFilter.class)
                .build();
    }

    private void writeProblem(HttpServletResponse response, int status, String code, String title)
            throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("""
                {"type":"https://api.splitwise.local/problems/%s","title":"%s","status":%d,"code":"%s"}"""
                .formatted(code, title, status, code));
    }
}
