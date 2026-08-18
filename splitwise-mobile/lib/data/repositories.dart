import '../core/api/api_client.dart';
import '../core/money/money.dart';
import 'models.dart';

class AuthRepository {
  AuthRepository(this._api);

  final ApiClient _api;

  Future<AuthSession> register({
    required String name,
    required String email,
    required String password,
    required String currency,
  }) async {
    final json = await _api.post('/auth/register', skipAuth: true, body: {
      'name': name,
      'email': email,
      'password': password,
      'defaultCurrency': currency,
    });
    return _persist(AuthSession.fromJson(json));
  }

  Future<AuthSession> login({required String email, required String password}) async {
    final json = await _api.post(
      '/auth/login',
      skipAuth: true,
      body: {'email': email, 'password': password},
    );
    return _persist(AuthSession.fromJson(json));
  }

  Future<void> logout() => _api.tokenStorage.clear();

  Future<CurrentUser> me() async =>
      CurrentUser.fromJson(await _api.get('/users/me'));

  Future<AuthSession> _persist(AuthSession session) async {
    await _api.tokenStorage.save(
      accessToken: session.accessToken,
      refreshToken: session.refreshToken,
    );
    return session;
  }
}

class GroupRepository {
  GroupRepository(this._api);

  final ApiClient _api;

  Future<List<GroupModel>> list() async {
    final json = await _api.getList('/groups');
    return json.map((g) => GroupModel.fromJson(g as Map<String, dynamic>)).toList();
  }

  Future<GroupModel> get(String groupId) async =>
      GroupModel.fromJson(await _api.get('/groups/$groupId'));

  Future<GroupModel> create({
    required String name,
    required String type,
    required String currency,
    required bool simplifyDebts,
    required List<({String name, String email})> invites,
  }) async {
    final json = await _api.post('/groups', body: {
      'name': name,
      'type': type,
      'defaultCurrency': currency,
      'simplifyDebts': simplifyDebts,
      'invites': invites.map((i) => {'name': i.name, 'email': i.email}).toList(),
    });
    return GroupModel.fromJson(json);
  }

  Future<GroupModel> addMember(String groupId, {required String name, required String email}) async =>
      GroupModel.fromJson(
        await _api.post('/groups/$groupId/members', body: {'name': name, 'email': email}),
      );
}

class ExpenseRepository {
  ExpenseRepository(this._api);

  final ApiClient _api;

  Future<List<ExpenseModel>> listForGroup(String groupId) async {
    final json = await _api.get('/groups/$groupId/expenses');
    return (json['items'] as List<dynamic>? ?? [])
        .map((e) => ExpenseModel.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  /// [idempotencyKey] va generata una volta e riusata da tutti i tentativi della stessa
  /// spesa: e' cio' che impedisce a un retry di creare un duplicato.
  Future<ExpenseModel> create({
    required String groupId,
    required String description,
    String? notes,
    required Money total,
    required DateTime date,
    required String category,
    required List<({String userId, Money amount})> payers,
    required String strategy,
    required List<({String userId, String? value})> participants,
    required String idempotencyKey,
  }) async {
    final json = await _api.post(
      '/groups/$groupId/expenses',
      idempotencyKey: idempotencyKey,
      body: {
        'description': description,
        'notes': notes,
        'total': total.toJson(),
        'date': _date(date),
        'category': category,
        'payers': payers
            .map((p) => {'userId': p.userId, 'amount': p.amount.toJson()})
            .toList(),
        'split': {
          'strategy': strategy,
          'participants': participants
              .map((p) => {'userId': p.userId, if (p.value != null) 'value': p.value})
              .toList(),
        },
      },
    );
    return ExpenseModel.fromJson(json);
  }

  Future<void> delete(String expenseId) => _api.delete('/expenses/$expenseId');

  static String _date(DateTime date) =>
      '${date.year.toString().padLeft(4, '0')}-'
      '${date.month.toString().padLeft(2, '0')}-'
      '${date.day.toString().padLeft(2, '0')}';
}

class BalanceRepository {
  BalanceRepository(this._api);

  final ApiClient _api;

  Future<GroupBalances> ofGroup(String groupId) async =>
      GroupBalances.fromJson(await _api.get('/groups/$groupId/balances'));

  Future<SuggestedSettlements> suggested(String groupId) async =>
      SuggestedSettlements.fromJson(await _api.get('/groups/$groupId/settlements/suggested'));

  Future<SettlementResult> settle({
    required String groupId,
    required String fromUserId,
    required String toUserId,
    required Money amount,
    required DateTime date,
    required String method,
  }) async {
    final json = await _api.post('/groups/$groupId/settlements', body: {
      'fromUserId': fromUserId,
      'toUserId': toUserId,
      'amount': amount.toJson(),
      'date': ExpenseRepository._date(date),
      'method': method,
    });
    return SettlementResult.fromJson(json);
  }

  Future<DashboardModel> dashboard() async =>
      DashboardModel.fromJson(await _api.get('/users/me/dashboard'));
}
