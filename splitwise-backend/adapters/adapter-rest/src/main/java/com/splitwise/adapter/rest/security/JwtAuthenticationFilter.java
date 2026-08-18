package com.splitwise.adapter.rest.security;

import com.splitwise.application.common.AuthenticationException;
import com.splitwise.application.port.out.security.AccessTokenVerifier;
import com.splitwise.domain.user.UserId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Autenticazione a partire dal token bearer.
 * <p>
 * Il principal e' un {@link UserId} del dominio: i controller lo ricevono gia' tipizzato con
 * {@code @AuthenticationPrincipal}, senza dover riconvertire stringhe a ogni metodo.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final AccessTokenVerifier tokenVerifier;

    public JwtAuthenticationFilter(AccessTokenVerifier tokenVerifier) {
        this.tokenVerifier = tokenVerifier;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith(BEARER)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                UserId userId = tokenVerifier.verifyAccessToken(header.substring(BEARER.length()));
                var authentication = new UsernamePasswordAuthenticationToken(userId, null, List.of());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (AuthenticationException e) {
                // Token non valido: si prosegue senza autenticazione e sara' l'entry point a
                // rispondere 401. Interrompere qui impedirebbe di raggiungere gli endpoint pubblici.
                SecurityContextHolder.clearContext();
            }
        }

        chain.doFilter(request, response);
    }
}
