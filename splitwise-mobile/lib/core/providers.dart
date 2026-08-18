import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/models.dart';
import '../data/repositories.dart';
import 'api/api_client.dart';
import 'storage/token_storage.dart';

/// Radice del grafo delle dipendenze.
///
/// L'indirizzo del backend arriva da `--dart-define=API_BASE_URL=...`: compilarlo dentro
/// l'app significherebbe ricostruire il binario per cambiare ambiente.
const _defaultBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8080/api/v1', // emulatore Android verso l'host
);

final tokenStorageProvider = Provider<TokenStorage>((ref) => TokenStorage());

final apiClientProvider = Provider<ApiClient>((ref) {
  return ApiClient(
    baseUrl: _defaultBaseUrl,
    tokenStorage: ref.watch(tokenStorageProvider),
    onSessionExpired: () async => ref.read(sessionProvider.notifier).signOut(),
  );
});

final authRepositoryProvider =
    Provider<AuthRepository>((ref) => AuthRepository(ref.watch(apiClientProvider)));
final groupRepositoryProvider =
    Provider<GroupRepository>((ref) => GroupRepository(ref.watch(apiClientProvider)));
final expenseRepositoryProvider =
    Provider<ExpenseRepository>((ref) => ExpenseRepository(ref.watch(apiClientProvider)));
final balanceRepositoryProvider =
    Provider<BalanceRepository>((ref) => BalanceRepository(ref.watch(apiClientProvider)));

/// Stato della sessione: guida sia la navigazione sia il comportamento su 401.
class SessionNotifier extends StateNotifier<AsyncValue<CurrentUser?>> {
  SessionNotifier(this._ref) : super(const AsyncValue.loading()) {
    _restore();
  }

  final Ref _ref;

  Future<void> _restore() async {
    final token = await _ref.read(tokenStorageProvider).accessToken();
    if (token == null) {
      state = const AsyncValue.data(null);
      return;
    }
    try {
      state = AsyncValue.data(await _ref.read(authRepositoryProvider).me());
    } catch (_) {
      // Token presente ma non piu' valido: si riparte dal login senza mostrare un errore.
      await signOut();
    }
  }

  Future<void> signIn(CurrentUser user) async => state = AsyncValue.data(user);

  Future<void> signOut() async {
    await _ref.read(authRepositoryProvider).logout();
    state = const AsyncValue.data(null);
  }
}

final sessionProvider =
    StateNotifierProvider<SessionNotifier, AsyncValue<CurrentUser?>>(SessionNotifier.new);

final dashboardProvider = FutureProvider.autoDispose<DashboardModel>(
  (ref) => ref.watch(balanceRepositoryProvider).dashboard(),
);

final groupsProvider = FutureProvider.autoDispose<List<GroupModel>>(
  (ref) => ref.watch(groupRepositoryProvider).list(),
);

final groupProvider = FutureProvider.autoDispose.family<GroupModel, String>(
  (ref, groupId) => ref.watch(groupRepositoryProvider).get(groupId),
);

final groupExpensesProvider = FutureProvider.autoDispose.family<List<ExpenseModel>, String>(
  (ref, groupId) => ref.watch(expenseRepositoryProvider).listForGroup(groupId),
);

final groupBalancesProvider = FutureProvider.autoDispose.family<GroupBalances, String>(
  (ref, groupId) => ref.watch(balanceRepositoryProvider).ofGroup(groupId),
);

final suggestedSettlementsProvider =
    FutureProvider.autoDispose.family<SuggestedSettlements, String>(
  (ref, groupId) => ref.watch(balanceRepositoryProvider).suggested(groupId),
);
