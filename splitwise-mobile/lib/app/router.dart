import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../core/providers.dart';
import '../features/auth/login_page.dart';
import '../features/dashboard/dashboard_page.dart';
import '../features/expenses/expense_form_page.dart';
import '../features/groups/group_detail_page.dart';
import '../features/groups/group_create_page.dart';
import '../features/settlements/settle_up_page.dart';

/// Navigazione con guardia sulla sessione.
///
/// Le rotte sono nominate e parametriche anche per il deep link delle notifiche push:
/// toccare "Marco ha aggiunto una spesa" deve aprire direttamente quel gruppo.
final routerProvider = Provider<GoRouter>((ref) {
  return GoRouter(
    initialLocation: '/',
    redirect: (context, state) {
      final session = ref.read(sessionProvider);
      final loading = session.isLoading;
      final authenticated = session.valueOrNull != null;
      final onLogin = state.matchedLocation == '/login';

      if (loading) return null;
      if (!authenticated && !onLogin) return '/login';
      if (authenticated && onLogin) return '/';
      return null;
    },
    routes: [
      GoRoute(path: '/login', builder: (context, state) => const LoginPage()),
      GoRoute(path: '/', builder: (context, state) => const DashboardPage()),
      GoRoute(path: '/groups/new', builder: (context, state) => const GroupCreatePage()),
      GoRoute(
        path: '/groups/:groupId',
        builder: (context, state) =>
            GroupDetailPage(groupId: state.pathParameters['groupId']!),
        routes: [
          GoRoute(
            path: 'expenses/new',
            builder: (context, state) =>
                ExpenseFormPage(groupId: state.pathParameters['groupId']!),
          ),
          GoRoute(
            path: 'settle',
            builder: (context, state) =>
                SettleUpPage(groupId: state.pathParameters['groupId']!),
          ),
        ],
      ),
    ],
  );
});
