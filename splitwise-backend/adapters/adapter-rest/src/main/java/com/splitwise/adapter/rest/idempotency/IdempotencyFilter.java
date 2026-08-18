package com.splitwise.adapter.rest.idempotency;

import com.splitwise.application.port.out.system.IdempotencyStore;
import com.splitwise.domain.user.UserId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Deduplica delle scritture tramite header {@code Idempotency-Key}.
 * <p>
 * E' il pezzo che rende sicura la coda offline dell'app: il client genera la chiave sul
 * dispositivo, la persiste insieme alla richiesta e la riusa a ogni tentativo. Cosi' una rete
 * instabile puo' far arrivare la stessa POST cinque volte senza creare cinque spese.
 * <p>
 * Tre esiti possibili:
 * <ul>
 *   <li>chiave nuova: la richiesta procede e la risposta viene memorizzata;</li>
 *   <li>chiave nota con lo stesso corpo: si restituisce la risposta originale, senza rieseguire
 *       nulla, marcandola con {@code Idempotency-Replayed};</li>
 *   <li>chiave nota con corpo diverso: 422, perche' riusare una chiave per un'altra operazione e'
 *       un errore del client che non va nascosto.</li>
 * </ul>
 */
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    private static final String REPLAY_HEADER = "Idempotency-Replayed";

    private final IdempotencyStore store;

    public IdempotencyFilter(IdempotencyStore store) {
        this.store = store;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod())
                || request.getHeader(HEADER) == null
                || currentUser().isEmpty();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        UserId user = currentUser().orElseThrow();
        String key = request.getHeader(HEADER);
        String endpoint = request.getMethod() + " " + request.getRequestURI();

        CachedBodyHttpServletRequest cachedRequest =
                new CachedBodyHttpServletRequest(request, StreamUtils.copyToByteArray(request.getInputStream()));
        String requestHash = sha256(cachedRequest.body());

        Optional<IdempotencyStore.StoredResponse> stored = store.find(key, user, endpoint);
        if (stored.isPresent()) {
            replay(response, stored.get(), requestHash, endpoint);
            return;
        }

        ContentCachingResponseWrapper cachedResponse = new ContentCachingResponseWrapper(response);
        chain.doFilter(cachedRequest, cachedResponse);

        int status = cachedResponse.getStatus();
        byte[] body = cachedResponse.getContentAsByteArray();
        cachedResponse.copyBodyToResponse();

        // Si memorizzano solo gli esiti positivi: un errore va ritentato davvero, non replicato.
        if (status >= 200 && status < 300) {
            store.save(key, user, endpoint, requestHash, status, new String(body, StandardCharsets.UTF_8));
        }
    }

    private void replay(HttpServletResponse response, IdempotencyStore.StoredResponse stored,
                        String requestHash, String endpoint) throws IOException {
        if (!stored.requestHash().equals(requestHash)) {
            response.setStatus(HttpStatus.UNPROCESSABLE_ENTITY.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("""
                    {"type":"https://api.splitwise.local/problems/idempotency-key-reuse",\
                    "title":"Chiave di idempotenza gia' usata con un altro contenuto",\
                    "status":422,"code":"idempotency-key-reuse","instance":"%s"}"""
                    .formatted(endpoint));
            return;
        }
        response.setStatus(stored.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(REPLAY_HEADER, "true");
        if (stored.body() != null) {
            response.getWriter().write(stored.body());
        }
    }

    private Optional<UserId> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserId userId)) {
            return Optional.empty();
        }
        return Optional.of(userId);
    }

    private String sha256(byte[] payload) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 non disponibile", e);
        }
    }
}
