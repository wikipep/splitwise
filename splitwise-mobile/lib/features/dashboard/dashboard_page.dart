import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/providers.dart';
import '../../data/models.dart';
import '../common/money_text.dart';

/// Schermata iniziale: quanto ti devono, quanto devi, e il dettaglio per gruppo e per amico.
class DashboardPage extends ConsumerWidget {
  const DashboardPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final dashboard = ref.watch(dashboardProvider);

    return Scaffold(
      appBar: AppBar(
        title: const Text('I tuoi conti'),
        actions: [
          IconButton(
            tooltip: 'Esci',
            icon: const Icon(Icons.logout),
            onPressed: () => ref.read(sessionProvider.notifier).signOut(),
          ),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => context.push('/groups/new'),
        icon: const Icon(Icons.group_add),
        label: const Text('Nuovo gruppo'),
      ),
      body: dashboard.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (error, _) => _ErrorView(
          message: '$error',
          onRetry: () => ref.invalidate(dashboardProvider),
        ),
        data: (data) => RefreshIndicator(
          onRefresh: () async => ref.invalidate(dashboardProvider),
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              _TotalsCard(data: data),
              const SizedBox(height: 24),
              Text('Gruppi', style: Theme.of(context).textTheme.titleMedium),
              const SizedBox(height: 8),
              if (data.groups.isEmpty)
                const _EmptyHint('Nessun gruppo: creane uno per iniziare a dividere le spese.')
              else
                ...data.groups.map((group) => Card(
                      child: ListTile(
                        title: Text(group.name),
                        trailing: MoneyList(group.yourBalance),
                        onTap: () => context.push('/groups/${group.groupId}'),
                      ),
                    )),
              const SizedBox(height: 24),
              Text('Persone', style: Theme.of(context).textTheme.titleMedium),
              const SizedBox(height: 8),
              if (data.friends.isEmpty)
                const _EmptyHint('Nessuna posizione aperta con altre persone.')
              else
                ...data.friends.map((friend) => Card(
                      child: ListTile(
                        leading: CircleAvatar(child: Text(_initials(friend.user.name))),
                        title: Text(friend.user.name),
                        trailing: MoneyList(friend.balance),
                      ),
                    )),
            ],
          ),
        ),
      ),
    );
  }

  static String _initials(String name) =>
      name.trim().isEmpty ? '?' : name.trim()[0].toUpperCase();
}

class _TotalsCard extends StatelessWidget {
  const _TotalsCard({required this.data});

  final DashboardModel data;

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceAround,
          children: [
            _Total(label: 'Ti devono', amounts: data.youAreOwed),
            const SizedBox(height: 48, child: VerticalDivider()),
            _Total(label: 'Devi', amounts: data.youOwe),
          ],
        ),
      ),
    );
  }
}

class _Total extends StatelessWidget {
  const _Total({required this.label, required this.amounts});

  final String label;
  final List<dynamic> amounts;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Text(label, style: Theme.of(context).textTheme.labelLarge),
        const SizedBox(height: 4),
        // Un elenco e non un totale: importi in valute diverse non si sommano.
        MoneyList(amounts.cast(), emptyLabel: '—'),
      ],
    );
  }
}

class _EmptyHint extends StatelessWidget {
  const _EmptyHint(this.message);

  final String message;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 12),
        child: Text(message, style: Theme.of(context).textTheme.bodyMedium),
      );
}

class _ErrorView extends StatelessWidget {
  const _ErrorView({required this.message, required this.onRetry});

  final String message;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(message, textAlign: TextAlign.center),
              const SizedBox(height: 16),
              FilledButton(onPressed: onRetry, child: const Text('Riprova')),
            ],
          ),
        ),
      );
}
