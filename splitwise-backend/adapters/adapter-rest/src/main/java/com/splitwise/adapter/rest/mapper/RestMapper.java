package com.splitwise.adapter.rest.mapper;

import com.splitwise.adapter.rest.dto.AuthDtos;
import com.splitwise.adapter.rest.dto.BalanceDtos;
import com.splitwise.adapter.rest.dto.DashboardDtos;
import com.splitwise.adapter.rest.dto.ExpenseDtos;
import com.splitwise.adapter.rest.dto.GroupDtos;
import com.splitwise.adapter.rest.dto.MoneyDto;
import com.splitwise.adapter.rest.dto.SettlementDtos;
import com.splitwise.adapter.rest.dto.UserRefDto;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.dto.AuthResult;
import com.splitwise.application.dto.DashboardView;
import com.splitwise.application.dto.DebtEdgeView;
import com.splitwise.application.dto.ExpenseRevisionView;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.dto.GroupBalancesView;
import com.splitwise.application.dto.GroupView;
import com.splitwise.application.dto.RecordSettlementResult;
import com.splitwise.application.dto.SettlementView;
import com.splitwise.application.dto.SimplifiedDebtsView;
import com.splitwise.application.dto.UserView;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.split.ParticipantInput;
import com.splitwise.domain.split.SplitRequest;
import com.splitwise.domain.user.UserId;

import java.util.List;

/**
 * Conversione fra i DTO HTTP e i tipi applicativi.
 * <p>
 * E' il confine che tiene separato il contratto pubblico dell'API dalla forma interna dei dati:
 * grazie a questo strato si puo' rinominare un campo del dominio senza rompere l'app mobile, e
 * viceversa far evolvere l'API senza toccare il dominio.
 */
public final class RestMapper {

    private RestMapper() {
    }

    // ---------- richieste ----------

    public static List<Payer> toPayers(List<ExpenseDtos.PayerDto> payers) {
        return payers.stream()
                .map(p -> Payer.of(UserId.of(p.userId()), p.amount().toDomain()))
                .toList();
    }

    public static SplitRequest toSplitRequest(ExpenseDtos.SplitDto split) {
        return new SplitRequest(split.strategy(), split.participants().stream()
                .map(p -> ParticipantInput.of(UserId.of(p.userId()), p.value()))
                .toList());
    }

    // ---------- risposte ----------

    public static ExpenseDtos.Response toResponse(ExpenseView view) {
        return new ExpenseDtos.Response(
                view.id().value(),
                view.groupId() == null ? null : view.groupId().value(),
                view.description(),
                view.notes(),
                MoneyDto.from(view.total()),
                view.date(),
                view.category(),
                view.splitStrategy(),
                view.payers().stream()
                        .map(p -> new ExpenseDtos.PayerResponse(UserRefDto.from(p.user()),
                                MoneyDto.from(p.amount())))
                        .toList(),
                view.splits().stream()
                        .map(s -> new ExpenseDtos.ShareResponse(UserRefDto.from(s.user()),
                                MoneyDto.from(s.owed()),
                                new ExpenseDtos.ShareInputResponse(s.input().kind(), s.input().value())))
                        .toList(),
                view.netEffect().stream()
                        .map(n -> new ExpenseDtos.AmountResponse(UserRefDto.from(n.user()),
                                MoneyDto.from(n.amount())))
                        .toList(),
                view.version(),
                UserRefDto.from(view.createdBy()),
                view.createdAt(),
                view.updatedAt(),
                view.deleted());
    }

    public static ExpenseDtos.RevisionResponse toResponse(ExpenseRevisionView view) {
        return new ExpenseDtos.RevisionResponse(view.revisionNo(), view.type(),
                UserRefDto.from(view.actor()), view.at(),
                view.changes().stream()
                        .map(c -> new ExpenseDtos.ChangeResponse(c.field(), c.oldValue(), c.newValue()))
                        .toList());
    }

    public static BalanceDtos.GroupBalancesResponse toResponse(GroupBalancesView view) {
        return new BalanceDtos.GroupBalancesResponse(
                view.groupId().value(),
                view.simplifyDebts(),
                view.calculatedAt(),
                view.currencies().stream()
                        .map(c -> new BalanceDtos.CurrencyBalanceResponse(
                                c.currency().code(),
                                c.net().stream()
                                        .map(b -> new BalanceDtos.BalanceResponse(
                                                UserRefDto.from(b.user()), MoneyDto.from(b.amount())))
                                        .toList(),
                                c.pairwise().stream().map(RestMapper::toResponse).toList()))
                        .toList(),
                toMoney(view.viewerSummary()));
    }

    public static BalanceDtos.SimplifiedDebtsResponse toResponse(SimplifiedDebtsView view) {
        return new BalanceDtos.SimplifiedDebtsResponse(
                view.groupId().value(),
                view.algorithm(),
                view.generatedAt(),
                view.byCurrency().stream()
                        .map(c -> new BalanceDtos.CurrencySuggestionResponse(
                                c.currency().code(),
                                c.transactions().stream().map(RestMapper::toResponse).toList(),
                                c.transactionCountBefore(),
                                c.transactionCountAfter()))
                        .toList());
    }

    public static BalanceDtos.DebtEdgeResponse toResponse(DebtEdgeView edge) {
        return new BalanceDtos.DebtEdgeResponse(UserRefDto.from(edge.from()),
                UserRefDto.from(edge.to()), MoneyDto.from(edge.amount()));
    }

    public static SettlementDtos.Response toResponse(SettlementView view) {
        return new SettlementDtos.Response(
                view.id().value(),
                view.groupId() == null ? null : view.groupId().value(),
                UserRefDto.from(view.from()),
                UserRefDto.from(view.to()),
                MoneyDto.from(view.amount()),
                view.settledOn(),
                view.method(),
                view.notes(),
                view.createdAt(),
                view.deleted());
    }

    public static SettlementDtos.RecordResponse toResponse(RecordSettlementResult result) {
        return new SettlementDtos.RecordResponse(
                toResponse(result.settlement()),
                toResponse(result.balancesAfter()),
                result.warnings().stream()
                        .map(w -> new SettlementDtos.WarningResponse(w.code(), w.message()))
                        .toList());
    }

    public static GroupDtos.Response toResponse(GroupView view) {
        return new GroupDtos.Response(
                view.id().value(),
                view.name(),
                view.type(),
                view.defaultCurrency().code(),
                view.simplifyDebts(),
                view.members().stream()
                        .map(m -> new GroupDtos.MemberResponse(UserRefDto.from(m.user()), m.role(),
                                m.joinedAt()))
                        .toList(),
                toMoney(view.viewerBalance()),
                view.createdAt());
    }

    public static AuthDtos.UserResponse toResponse(UserView view) {
        return new AuthDtos.UserResponse(view.id().value(), view.name(), view.email(),
                view.defaultCurrency().code(), view.avatarUrl(), view.locale(), view.status());
    }

    public static AuthDtos.TokenResponse toResponse(AuthResult result) {
        return new AuthDtos.TokenResponse(result.accessToken(), result.refreshToken(),
                result.expiresInSeconds(), toResponse(result.user()));
    }

    public static DashboardDtos.DashboardResponse toResponse(DashboardView view) {
        return new DashboardDtos.DashboardResponse(
                new DashboardDtos.Totals(toMoney(view.youAreOwed()), toMoney(view.youOwe())),
                view.groups().stream()
                        .map(g -> new DashboardDtos.GroupSummary(g.groupId().value(), g.name(),
                                toMoney(g.yourBalance())))
                        .toList(),
                view.friends().stream()
                        .map(f -> new DashboardDtos.FriendSummary(UserRefDto.from(f.user()),
                                toMoney(f.balance())))
                        .toList());
    }

    public static DashboardDtos.ActivityResponse toResponse(ActivityEntry entry) {
        return new DashboardDtos.ActivityResponse(entry.id(), entry.actorId().value(),
                entry.groupId() == null ? null : entry.groupId().value(),
                entry.subjectType(), entry.subjectId(), entry.type(), entry.summary(),
                entry.payload(), entry.at());
    }

    private static List<MoneyDto> toMoney(List<Money> amounts) {
        return amounts.stream().map(MoneyDto::from).toList();
    }
}
