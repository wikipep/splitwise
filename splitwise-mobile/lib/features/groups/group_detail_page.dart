import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/providers.dart';
import '../../data/models.dart';
import '../common/money_text.dart';

/// Dettaglio del gruppo: elenco spese e saldi, con l'accesso al saldo dei conti.
class GroupDetailPage extends ConsumerWidget {
  const GroupDetailPage({super.key, required this.groupId});

  final String groupId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final group = ref.watch(groupProvider(groupId));

    return DefaultTabController(
      length: 2,
      child: Scaffold(
        appBar: AppBar(
          title: Text(group.valueOrNull?.name ?? 'Gruppo'),
          bottom: const TabBar(
            tabs: [Tab(text: 'Spese'), Tab(text: 'Saldi')],
          ),
        ),
        floatingActionButton: FloatingActionButton.extended(
          onPressed: () => context.push('/groups/$groupId/expenses/new'),
          icon: const Icon(Icons.add),
          label: const Text('Aggiungi spesa'),
        ),
        body: TabBarView(
          children: [
            _ExpensesTab(groupId: groupId),
            _BalancesTab(groupId: groupId),
          ],
        ),
      ),
    );
  }
}

class _ExpensesTab extends ConsumerWidget {
  const _ExpensesTab({required this.groupId});

  final String groupId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final expenses = ref.watch(groupExpensesProvider(groupId));
    final session = ref.watch(sessionProvider).valueOrNull;

    return expenses.when(
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (error, _) => Center(child: Text('$error')),
      data: (items) => items.isEmpty
          ? const Center(child: Text('Nessuna spesa registrata.'))
          : RefreshIndicator(
              onRefresh: () async => ref.invalidate(groupExpensesProvider(groupId)),
              child: ListView.separated(
                padding: const EdgeInsets.only(bottom: 96),
                itemCount: items.length,
                separatorBuilder: (_, __) => const Divider(height: 1),
                itemBuilder: (context, index) {
                  final expense = items[index];
                  final mine = expense.netEffect
                      .where((n) => n.user.id == session?.id)
                      .map((n) => n.amount)
                      .toList();

                  return ListTile(
                    title: Text(expense.description),
                    subtitle: Text(
                      '${_formatDate(expense.date)} · '
                      'anticipato da ${expense.payers.map((p) => p.user.name).join(', ')}',
                    ),
                    trailing: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      crossAxisAlignment: CrossAxisAlignment.end,
                      children: [
                        Text(expense.total.format()),
                        // netEffect arriva gia' calcolato nella risposta: nessuna chiamata
                        // aggiuntiva per sapere come cambia la posizione dell'utente.
                        if (mine.isNotEmpty)
                          MoneyText(mine.first,
                              style: Theme.of(context).textTheme.bodySmall),
                      ],
                    ),
                  );
                },
              ),
            ),
    );
  }

  static String _formatDate(DateTime date) =>
      '${date.day.toString().padLeft(2, '0')}/${date.month.toString().padLeft(2, '0')}';
}

class _BalancesTab extends ConsumerWidget {
  const _BalancesTab({required this.groupId});

  final String groupId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final balances = ref.watch(groupBalancesProvider(groupId));
    final suggested = ref.watch(suggestedSettlementsProvider(groupId));

    return balances.when(
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (error, _) => Center(child: Text('$error')),
      data: (data) => RefreshIndicator(
        onRefresh: () async {
          ref.invalidate(groupBalancesProvider(groupId));
          ref.invalidate(suggestedSettlementsProvider(groupId));
        },
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 96),
          children: [
            // Una sezione per valuta: gli importi non vengono mai sommati fra loro.
            for (final currency in data.currencies) ...[
              Text(currency.currency, style: Theme.of(context).textTheme.titleMedium),
              const SizedBox(height: 8),
              ...currency.net.map((entry) => ListTile(
                    dense: true,
                    leading: CircleAvatar(
                      child: Text(entry.user.name.characters.first.toUpperCase()),
                    ),
                    title: Text(entry.user.name),
                    subtitle: Text(entry.amount.isZero
                        ? 'in pari'
                        : entry.amount.isPositive
                            ? 'e\' a credito'
                            : 'e\' a debito'),
                    trailing: MoneyText(entry.amount),
                  )),
              const SizedBox(height: 16),
            ],
            if (data.currencies.isEmpty)
              const Padding(
                padding: EdgeInsets.symmetric(vertical: 24),
                child: Text('Nessun movimento: i conti sono a zero.'),
              ),
            const Divider(),
            const SizedBox(height: 8),
            Row(
              children: [
                Expanded(
                  child: Text(
                    data.simplifyDebts
                        ? 'Pagamenti suggeriti (debiti semplificati)'
                        : 'Pagamenti suggeriti',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                ),
                TextButton(
                  onPressed: () => context.push('/groups/$groupId/settle'),
                  child: const Text('Salda'),
                ),
              ],
            ),
            suggested.when(
              loading: () => const Padding(
                padding: EdgeInsets.all(16),
                child: Center(child: CircularProgressIndicator()),
              ),
              error: (error, _) => Text('$error'),
              data: (suggestions) => Column(
                children: [
                  for (final entry in suggestions.byCurrency.entries)
                    for (final edge in entry.value)
                      ListTile(
                        dense: true,
                        leading: const Icon(Icons.arrow_forward),
                        title: Text('${edge.from.name} paga ${edge.to.name}'),
                        trailing: Text(edge.amount.format()),
                      ),
                  if (suggestions.byCurrency.isEmpty)
                    const Padding(
                      padding: EdgeInsets.symmetric(vertical: 12),
                      child: Text('Nessun pagamento necessario.'),
                    ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
