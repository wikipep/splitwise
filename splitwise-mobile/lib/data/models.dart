import '../core/money/money.dart';

/// Modelli di trasporto dell'API.
///
/// Scritti a mano e non generati: il progetto resta compilabile subito dopo `flutter pub get`,
/// senza un passaggio di code generation. Quando lo spec OpenAPI sara' congelato, questi tipi
/// vanno sostituiti dal client generato (`openapi-generator` con il generatore `dart-dio`),
/// che elimina il rischio di divergenza fra contratto e modelli.

class UserRef {
  const UserRef({required this.id, required this.name, this.avatarUrl, this.ghost = false});

  final String id;
  final String name;
  final String? avatarUrl;
  final bool ghost;

  factory UserRef.fromJson(Map<String, dynamic> json) => UserRef(
        id: json['id'] as String,
        name: json['name'] as String,
        avatarUrl: json['avatarUrl'] as String?,
        ghost: json['ghost'] as bool? ?? false,
      );
}

class AuthSession {
  const AuthSession({
    required this.accessToken,
    required this.refreshToken,
    required this.user,
  });

  final String accessToken;
  final String refreshToken;
  final CurrentUser user;

  factory AuthSession.fromJson(Map<String, dynamic> json) => AuthSession(
        accessToken: json['accessToken'] as String,
        refreshToken: json['refreshToken'] as String,
        user: CurrentUser.fromJson(json['user'] as Map<String, dynamic>),
      );
}

class CurrentUser {
  const CurrentUser({
    required this.id,
    required this.name,
    required this.email,
    required this.defaultCurrency,
  });

  final String id;
  final String name;
  final String email;
  final String defaultCurrency;

  factory CurrentUser.fromJson(Map<String, dynamic> json) => CurrentUser(
        id: json['id'] as String,
        name: json['name'] as String,
        email: json['email'] as String,
        defaultCurrency: json['defaultCurrency'] as String? ?? 'EUR',
      );
}

class GroupMember {
  const GroupMember({required this.user, required this.role});

  final UserRef user;
  final String role;

  factory GroupMember.fromJson(Map<String, dynamic> json) => GroupMember(
        user: UserRef.fromJson(json['user'] as Map<String, dynamic>),
        role: json['role'] as String? ?? 'MEMBER',
      );
}

class GroupModel {
  const GroupModel({
    required this.id,
    required this.name,
    required this.type,
    required this.defaultCurrency,
    required this.simplifyDebts,
    required this.members,
    required this.viewerBalance,
  });

  final String id;
  final String name;
  final String type;
  final String defaultCurrency;
  final bool simplifyDebts;
  final List<GroupMember> members;

  /// Posizione dell'utente, una voce per valuta. Mai un totale unico: le valute non si sommano.
  final List<Money> viewerBalance;

  factory GroupModel.fromJson(Map<String, dynamic> json) => GroupModel(
        id: json['id'] as String,
        name: json['name'] as String,
        type: json['type'] as String? ?? 'OTHER',
        defaultCurrency: json['defaultCurrency'] as String? ?? 'EUR',
        simplifyDebts: json['simplifyDebts'] as bool? ?? true,
        members: (json['members'] as List<dynamic>? ?? [])
            .map((m) => GroupMember.fromJson(m as Map<String, dynamic>))
            .toList(),
        viewerBalance: _moneyList(json['viewerBalance']),
      );
}

class ExpenseShare {
  const ExpenseShare({required this.user, required this.owed});

  final UserRef user;
  final Money owed;

  factory ExpenseShare.fromJson(Map<String, dynamic> json) => ExpenseShare(
        user: UserRef.fromJson(json['user'] as Map<String, dynamic>),
        owed: Money.fromJson(json['owed'] as Map<String, dynamic>),
      );
}

class ExpenseAmount {
  const ExpenseAmount({required this.user, required this.amount});

  final UserRef user;
  final Money amount;

  factory ExpenseAmount.fromJson(Map<String, dynamic> json) => ExpenseAmount(
        user: UserRef.fromJson(json['user'] as Map<String, dynamic>),
        amount: Money.fromJson(json['amount'] as Map<String, dynamic>),
      );
}

class ExpenseModel {
  const ExpenseModel({
    required this.id,
    required this.groupId,
    required this.description,
    required this.total,
    required this.date,
    required this.category,
    required this.splitStrategy,
    required this.payers,
    required this.splits,
    required this.netEffect,
    required this.version,
    required this.createdBy,
  });

  final String id;
  final String? groupId;
  final String description;
  final Money total;
  final DateTime date;
  final String category;
  final String splitStrategy;
  final List<ExpenseAmount> payers;
  final List<ExpenseShare> splits;

  /// Quanto ciascuno ha messo in piu' o in meno rispetto al dovuto: arriva gia' calcolato
  /// dal server, cosi' la lista si aggiorna senza una seconda chiamata ai saldi.
  final List<ExpenseAmount> netEffect;

  /// Versione da rimandare in `If-Match` quando si modifica la spesa.
  final int version;
  final UserRef createdBy;

  factory ExpenseModel.fromJson(Map<String, dynamic> json) => ExpenseModel(
        id: json['id'] as String,
        groupId: json['groupId'] as String?,
        description: json['description'] as String,
        total: Money.fromJson(json['total'] as Map<String, dynamic>),
        date: DateTime.parse(json['date'] as String),
        category: json['category'] as String? ?? 'GENERAL',
        splitStrategy: json['splitStrategy'] as String? ?? 'EQUAL',
        payers: (json['payers'] as List<dynamic>? ?? [])
            .map((p) => ExpenseAmount(
                  user: UserRef.fromJson(p['user'] as Map<String, dynamic>),
                  amount: Money.fromJson(p['amount'] as Map<String, dynamic>),
                ))
            .toList(),
        splits: (json['splits'] as List<dynamic>? ?? [])
            .map((s) => ExpenseShare.fromJson(s as Map<String, dynamic>))
            .toList(),
        netEffect: (json['netEffect'] as List<dynamic>? ?? [])
            .map((n) => ExpenseAmount.fromJson(n as Map<String, dynamic>))
            .toList(),
        version: json['version'] as int? ?? 1,
        createdBy: UserRef.fromJson(json['createdBy'] as Map<String, dynamic>),
      );
}

class BalanceEntry {
  const BalanceEntry({required this.user, required this.amount});

  final UserRef user;
  final Money amount;

  factory BalanceEntry.fromJson(Map<String, dynamic> json) => BalanceEntry(
        user: UserRef.fromJson(json['user'] as Map<String, dynamic>),
        amount: Money.fromJson(json['amount'] as Map<String, dynamic>),
      );
}

class DebtEdge {
  const DebtEdge({required this.from, required this.to, required this.amount});

  final UserRef from;
  final UserRef to;
  final Money amount;

  factory DebtEdge.fromJson(Map<String, dynamic> json) => DebtEdge(
        from: UserRef.fromJson(json['from'] as Map<String, dynamic>),
        to: UserRef.fromJson(json['to'] as Map<String, dynamic>),
        amount: Money.fromJson(json['amount'] as Map<String, dynamic>),
      );
}

class CurrencyBalances {
  const CurrencyBalances({required this.currency, required this.net, required this.pairwise});

  final String currency;
  final List<BalanceEntry> net;
  final List<DebtEdge> pairwise;

  factory CurrencyBalances.fromJson(Map<String, dynamic> json) => CurrencyBalances(
        currency: json['currency'] as String,
        net: (json['net'] as List<dynamic>? ?? [])
            .map((b) => BalanceEntry.fromJson(b as Map<String, dynamic>))
            .toList(),
        pairwise: (json['pairwise'] as List<dynamic>? ?? [])
            .map((d) => DebtEdge.fromJson(d as Map<String, dynamic>))
            .toList(),
      );
}

class GroupBalances {
  const GroupBalances({
    required this.groupId,
    required this.simplifyDebts,
    required this.currencies,
    required this.viewerSummary,
  });

  final String groupId;
  final bool simplifyDebts;
  final List<CurrencyBalances> currencies;
  final List<Money> viewerSummary;

  factory GroupBalances.fromJson(Map<String, dynamic> json) => GroupBalances(
        groupId: json['groupId'] as String,
        simplifyDebts: json['simplifyDebts'] as bool? ?? true,
        currencies: (json['currencies'] as List<dynamic>? ?? [])
            .map((c) => CurrencyBalances.fromJson(c as Map<String, dynamic>))
            .toList(),
        viewerSummary: _moneyList(json['viewerSummary']),
      );
}

class SuggestedSettlements {
  const SuggestedSettlements({required this.algorithm, required this.byCurrency});

  final String algorithm;
  final Map<String, List<DebtEdge>> byCurrency;

  factory SuggestedSettlements.fromJson(Map<String, dynamic> json) {
    final byCurrency = <String, List<DebtEdge>>{};
    for (final entry in json['byCurrency'] as List<dynamic>? ?? []) {
      final map = entry as Map<String, dynamic>;
      byCurrency[map['currency'] as String] = (map['transactions'] as List<dynamic>? ?? [])
          .map((t) => DebtEdge.fromJson(t as Map<String, dynamic>))
          .toList();
    }
    return SuggestedSettlements(
      algorithm: json['algorithm'] as String? ?? '',
      byCurrency: byCurrency,
    );
  }
}

class SettlementResult {
  const SettlementResult({required this.balancesAfter, required this.warnings});

  final GroupBalances balancesAfter;

  /// Segnalazioni non bloccanti: per esempio un rimborso superiore al dovuto.
  final List<String> warnings;

  factory SettlementResult.fromJson(Map<String, dynamic> json) => SettlementResult(
        balancesAfter: GroupBalances.fromJson(json['balancesAfter'] as Map<String, dynamic>),
        warnings: (json['warnings'] as List<dynamic>? ?? [])
            .map((w) => (w as Map<String, dynamic>)['message'].toString())
            .toList(),
      );
}

class DashboardModel {
  const DashboardModel({
    required this.youAreOwed,
    required this.youOwe,
    required this.groups,
    required this.friends,
  });

  final List<Money> youAreOwed;
  final List<Money> youOwe;
  final List<GroupSummary> groups;
  final List<FriendSummary> friends;

  factory DashboardModel.fromJson(Map<String, dynamic> json) {
    final totals = json['totals'] as Map<String, dynamic>? ?? {};
    return DashboardModel(
      youAreOwed: _moneyList(totals['youAreOwed']),
      youOwe: _moneyList(totals['youOwe']),
      groups: (json['groups'] as List<dynamic>? ?? [])
          .map((g) => GroupSummary.fromJson(g as Map<String, dynamic>))
          .toList(),
      friends: (json['friends'] as List<dynamic>? ?? [])
          .map((f) => FriendSummary.fromJson(f as Map<String, dynamic>))
          .toList(),
    );
  }
}

class GroupSummary {
  const GroupSummary({required this.groupId, required this.name, required this.yourBalance});

  final String groupId;
  final String name;
  final List<Money> yourBalance;

  factory GroupSummary.fromJson(Map<String, dynamic> json) => GroupSummary(
        groupId: json['groupId'] as String,
        name: json['name'] as String,
        yourBalance: _moneyList(json['yourBalance']),
      );
}

class FriendSummary {
  const FriendSummary({required this.user, required this.balance});

  final UserRef user;
  final List<Money> balance;

  factory FriendSummary.fromJson(Map<String, dynamic> json) => FriendSummary(
        user: UserRef.fromJson(json['user'] as Map<String, dynamic>),
        balance: _moneyList(json['balance']),
      );
}

List<Money> _moneyList(Object? raw) => (raw as List<dynamic>? ?? [])
    .map((m) => Money.fromJson(m as Map<String, dynamic>))
    .toList();
