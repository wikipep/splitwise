import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/api/api_exception.dart';
import '../../core/providers.dart';
import '../../data/models.dart';

/// Saldo dei conti: si sceglie uno dei pagamenti proposti e lo si registra.
///
/// Il pagamento vero avviene fuori dall'app - contanti, bonifico, applicazione di pagamento.
/// Qui si annota che e' avvenuto, ed e' l'unica cosa che l'app deve sapere.
class SettleUpPage extends ConsumerStatefulWidget {
  const SettleUpPage({super.key, required this.groupId});

  final String groupId;

  @override
  ConsumerState<SettleUpPage> createState() => _SettleUpPageState();
}

class _SettleUpPageState extends ConsumerState<SettleUpPage> {
  bool _busy = false;
  String? _error;

  Future<void> _settle(DebtEdge edge) async {
    setState(() {
      _busy = true;
      _error = null;
    });

    try {
      final result = await ref.read(balanceRepositoryProvider).settle(
            groupId: widget.groupId,
            fromUserId: edge.from.id,
            toUserId: edge.to.id,
            amount: edge.amount,
            date: DateTime.now(),
            method: 'BANK_TRANSFER',
          );

      ref.invalidate(groupBalancesProvider(widget.groupId));
      ref.invalidate(suggestedSettlementsProvider(widget.groupId));
      ref.invalidate(dashboardProvider);

      if (!mounted) return;
      // Le segnalazioni non bloccano l'operazione: il rimborso e' registrato comunque.
      if (result.warnings.isNotEmpty) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(result.warnings.first)));
      }
      context.pop();
    } on ApiException catch (e) {
      setState(() => _error = e.userMessage);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final suggested = ref.watch(suggestedSettlementsProvider(widget.groupId));

    return Scaffold(
      appBar: AppBar(title: const Text('Salda i conti')),
      body: suggested.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (error, _) => Center(child: Text('$error')),
        data: (data) {
          final edges = <DebtEdge>[
            for (final entry in data.byCurrency.entries) ...entry.value,
          ];

          if (edges.isEmpty) {
            return const Center(child: Text('I conti sono gia\' in pari.'));
          }

          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              if (data.algorithm == 'GREEDY_MAX_FLOW_HEURISTIC')
                const Padding(
                  padding: EdgeInsets.only(bottom: 12),
                  child: Text(
                    'I debiti sono stati semplificati: il numero di pagamenti e\' ridotto al '
                    'minimo, senza cambiare quanto ciascuno incassa o sborsa.',
                  ),
                ),
              ...edges.map((edge) => Card(
                    child: ListTile(
                      title: Text('${edge.from.name} paga ${edge.to.name}'),
                      subtitle: Text(edge.amount.format()),
                      trailing: FilledButton(
                        onPressed: _busy ? null : () => _settle(edge),
                        child: const Text('Registra'),
                      ),
                    ),
                  )),
              if (_error != null) ...[
                const SizedBox(height: 16),
                Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
              ],
            ],
          );
        },
      ),
    );
  }
}
