package com.splitwise.adapter.rest;

import com.splitwise.adapter.rest.dto.ExpenseDtos;
import com.splitwise.adapter.rest.dto.PageResponse;
import com.splitwise.adapter.rest.mapper.RestMapper;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.port.in.expense.CreateExpenseUseCase;
import com.splitwise.application.port.in.expense.DeleteExpenseUseCase;
import com.splitwise.application.port.in.expense.GetExpenseUseCase;
import com.splitwise.application.port.in.expense.ListGroupExpensesUseCase;
import com.splitwise.application.port.in.expense.RestoreExpenseUseCase;
import com.splitwise.application.port.in.expense.UpdateExpenseUseCase;
import com.splitwise.application.port.out.persistence.ExpenseFilter;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.user.UserId;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ExpenseController {

    private final CreateExpenseUseCase createExpense;
    private final UpdateExpenseUseCase updateExpense;
    private final DeleteExpenseUseCase deleteExpense;
    private final RestoreExpenseUseCase restoreExpense;
    private final GetExpenseUseCase getExpense;
    private final ListGroupExpensesUseCase listExpenses;

    public ExpenseController(CreateExpenseUseCase createExpense, UpdateExpenseUseCase updateExpense,
                             DeleteExpenseUseCase deleteExpense, RestoreExpenseUseCase restoreExpense,
                             GetExpenseUseCase getExpense, ListGroupExpensesUseCase listExpenses) {
        this.createExpense = createExpense;
        this.updateExpense = updateExpense;
        this.deleteExpense = deleteExpense;
        this.restoreExpense = restoreExpense;
        this.getExpense = getExpense;
        this.listExpenses = listExpenses;
    }

    @PostMapping("/groups/{groupId}/expenses")
    public ResponseEntity<ExpenseDtos.Response> create(@AuthenticationPrincipal UserId actor,
                                                       @PathVariable UUID groupId,
                                                       @Valid @RequestBody ExpenseDtos.CreateRequest request) {
        ExpenseView created = createExpense.create(new CreateExpenseUseCase.Command(
                actor, GroupId.of(groupId), request.description(), request.notes(),
                request.total().toDomain(), request.date(), request.category(),
                RestMapper.toPayers(request.payers()), RestMapper.toSplitRequest(request.split())));

        return ResponseEntity
                .created(URI.create("/api/v1/expenses/" + created.id()))
                .eTag(String.valueOf(created.version()))
                .body(RestMapper.toResponse(created));
    }

    @GetMapping("/expenses/{expenseId}")
    public ResponseEntity<ExpenseDtos.Response> get(@AuthenticationPrincipal UserId actor,
                                                    @PathVariable UUID expenseId) {
        ExpenseView view = getExpense.get(actor, ExpenseId.of(expenseId));
        return ResponseEntity.ok().eTag(String.valueOf(view.version())).body(RestMapper.toResponse(view));
    }

    /**
     * L'header {@code If-Match} e' obbligatorio: senza, due modifiche concorrenti si
     * sovrascriverebbero in silenzio. Il valore e' la versione ricevuta nell'ETag.
     */
    @PutMapping("/expenses/{expenseId}")
    public ResponseEntity<ExpenseDtos.Response> update(@AuthenticationPrincipal UserId actor,
                                                       @PathVariable UUID expenseId,
                                                       @RequestHeader("If-Match") String ifMatch,
                                                       @Valid @RequestBody ExpenseDtos.UpdateRequest request) {
        ExpenseView updated = updateExpense.update(new UpdateExpenseUseCase.Command(
                actor, ExpenseId.of(expenseId), ETags.parseVersion(ifMatch), request.description(),
                request.notes(), request.total().toDomain(), request.date(), request.category(),
                RestMapper.toPayers(request.payers()), RestMapper.toSplitRequest(request.split())));

        return ResponseEntity.ok().eTag(String.valueOf(updated.version()))
                .body(RestMapper.toResponse(updated));
    }

    @DeleteMapping("/expenses/{expenseId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserId actor,
                                       @PathVariable UUID expenseId) {
        deleteExpense.delete(actor, ExpenseId.of(expenseId));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/expenses/{expenseId}/restore")
    public ResponseEntity<ExpenseDtos.Response> restore(@AuthenticationPrincipal UserId actor,
                                                        @PathVariable UUID expenseId) {
        ExpenseView restored = restoreExpense.restore(actor, ExpenseId.of(expenseId));
        return ResponseEntity.ok().eTag(String.valueOf(restored.version()))
                .body(RestMapper.toResponse(restored));
    }

    @GetMapping("/groups/{groupId}/expenses")
    public PageResponse<ExpenseDtos.Response> list(
            @AuthenticationPrincipal UserId actor,
            @PathVariable UUID groupId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) ExpenseCategory category,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false, defaultValue = "false") boolean includeDeleted,
            @RequestParam(required = false, defaultValue = "50") int limit,
            @RequestParam(required = false) String cursor) {

        ExpenseFilter filter = new ExpenseFilter(from, to, category,
                userId == null ? null : UserId.of(userId), includeDeleted);

        return PageResponse.from(
                listExpenses.list(actor, GroupId.of(groupId), filter, new PageQuery(limit, cursor)),
                RestMapper::toResponse);
    }

    @GetMapping("/expenses/{expenseId}/revisions")
    public List<ExpenseDtos.RevisionResponse> revisions(@AuthenticationPrincipal UserId actor,
                                                        @PathVariable UUID expenseId) {
        return getExpense.revisions(actor, ExpenseId.of(expenseId)).stream()
                .map(RestMapper::toResponse)
                .toList();
    }
}
