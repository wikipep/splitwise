package com.splitwise.adapter.rest.error;

import com.splitwise.application.common.AccessDeniedException;
import com.splitwise.application.common.ApplicationException;
import com.splitwise.application.common.AuthenticationException;
import com.splitwise.application.common.ConcurrencyConflictException;
import com.splitwise.application.common.NotFoundException;
import com.splitwise.domain.shared.exception.DomainException;
import com.splitwise.domain.shared.exception.DomainExceptions;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingRequestHeaderException;

import java.util.List;
import java.util.Map;

/**
 * Traduzione delle eccezioni in risposte RFC 9457 ({@code application/problem+json}).
 * <p>
 * Il {@code type} deriva dal codice dell'eccezione: e' una stringa stabile su cui il client mobile
 * puo' ramificare, cosa che il testo del messaggio - localizzabile e soggetto a riscritture - non
 * permetterebbe.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String TYPE_PREFIX = "https://api.splitwise.local/problems/";

    /** Le violazioni di invariante sono 422: la richiesta e' ben formata ma contabilmente impossibile. */
    @ExceptionHandler(DomainException.class)
    public ProblemDetail handleDomain(DomainException exception, HttpServletRequest request) {
        HttpStatus status = DomainExceptions.NOT_A_GROUP_MEMBER.equals(exception.code())
                ? HttpStatus.FORBIDDEN
                : HttpStatus.UNPROCESSABLE_ENTITY;
        return problem(status, exception.code(), title(exception.code()), exception.getMessage(), request);
    }

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, exception.code(), "Risorsa non trovata",
                exception.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, exception.code(), "Accesso negato",
                exception.getMessage(), request);
    }

    /** 412 e non 409: la precondizione {@code If-Match} espressa dal client non e' soddisfatta. */
    @ExceptionHandler(ConcurrencyConflictException.class)
    public ProblemDetail handleConflict(ConcurrencyConflictException exception, HttpServletRequest request) {
        return problem(HttpStatus.PRECONDITION_FAILED, exception.code(), "Versione non aggiornata",
                exception.getMessage(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException exception,
                                              HttpServletRequest request) {
        HttpStatus status = "email-already-registered".equals(exception.code())
                ? HttpStatus.CONFLICT
                : HttpStatus.UNAUTHORIZED;
        return problem(status, exception.code(), "Autenticazione fallita", exception.getMessage(), request);
    }

    @ExceptionHandler(ApplicationException.class)
    public ProblemDetail handleApplication(ApplicationException exception, HttpServletRequest request) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, exception.code(), title(exception.code()),
                exception.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException exception,
                                          HttpServletRequest request) {
        List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of(
                        "field", error.getField(),
                        "message", String.valueOf(error.getDefaultMessage())))
                .toList();

        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "validation-error",
                "Richiesta non valida", "Alcuni campi non superano la validazione", request);
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingHeader(MissingRequestHeaderException exception,
                                             HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "missing-header",
                "Header obbligatorio mancante", exception.getMessage(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadable(HttpMessageNotReadableException exception,
                                          HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "malformed-request",
                "Corpo della richiesta illeggibile", "Il JSON inviato non e' interpretabile", request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException exception,
                                               HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-argument", "Parametro non valido",
                exception.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception exception, HttpServletRequest request) {
        // Il dettaglio interno resta nei log: al client non si espone mai lo stato del server.
        log.error("Errore non gestito su {} {}", request.getMethod(), request.getRequestURI(), exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Errore interno",
                "Si e' verificato un errore imprevisto", request);
    }

    private ProblemDetail problem(HttpStatus status, String code, String title, String detail,
                                  HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(java.net.URI.create(TYPE_PREFIX + code));
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance(java.net.URI.create(request.getRequestURI()));
        problem.setProperty("code", code);
        return problem;
    }

    private String title(String code) {
        return switch (code) {
            case DomainExceptions.PAYERS_SUM_MISMATCH ->
                    "La somma degli anticipi non corrisponde al totale";
            case DomainExceptions.SPLITS_SUM_MISMATCH ->
                    "La somma delle quote non corrisponde al totale";
            case DomainExceptions.CURRENCY_MISMATCH -> "Valute incoerenti";
            case DomainExceptions.INVALID_SPLIT_INPUT -> "Parametri di suddivisione non validi";
            case DomainExceptions.MEMBER_HAS_OUTSTANDING_BALANCE -> "Il membro ha un saldo aperto";
            case DomainExceptions.DUPLICATE_PARTICIPANT -> "Partecipante ripetuto";
            case DomainExceptions.SELF_SETTLEMENT -> "Rimborso verso se stessi";
            case DomainExceptions.EXPENSE_DELETED -> "Spesa eliminata";
            default -> "Operazione non eseguibile";
        };
    }
}
