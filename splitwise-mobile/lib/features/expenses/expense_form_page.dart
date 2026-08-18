import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:uuid/uuid.dart';

import '../../core/api/api_exception.dart';
import '../../core/money/money.dart';
import '../../core/providers.dart';
import '../../data/models.dart';
import 'split_preview.dart';

/// Form di inserimento spesa con anteprima delle quote.
///
/// La chiave di idempotenza viene generata all'apertura del form e riusata da ogni tentativo:
/// se l'invio fallisce per rete e l'utente ritocca il pulsante, il server riconosce la
/// richiesta e non crea una seconda spesa.
class ExpenseFormPage extends ConsumerStatefulWidget {
  const ExpenseFormPage({super.key, required this.groupId});

  final String groupId;

  @override
  ConsumerState<ExpenseFormPage> createState() => _ExpenseFormPageState();
}

class _ExpenseFormPageState extends ConsumerState<ExpenseFormPage> {
  final _formKey = GlobalKey<FormState>();
  final _description = TextEditingController();
  final _amount = TextEditingController();
  final _idempotencyKey = const Uuid().v4();

  final Map<String, TextEditingController> _splitValues = {};
  final Set<String> _participants = {};
  String? _payerId;
  String _strategy = 'EQUAL';
  String _category = 'GENERAL';
  DateTime _date = DateTime.now();
  bool _busy = false;
  String? _error;

  @override
  void dispose() {
    _description.dispose();
    _amount.dispose();
    for (final controller in _splitValues.values) {
      controller.dispose();
    }
    super.dispose();
  }

  Money? _total(String currency) {
    final text = _amount.text.trim().replaceAll(',', '.');
    if (text.isEmpty) return null;
    try {
      return Money.parse(text, currency);
    } on FormatException {
      return null;
    }
  }

  Map<String, Money> _preview(String currency) {
    final total = _total(currency);
    if (total == null || total.isZero || _participants.isEmpty) return {};
    try {
      return SplitPreview.compute(
        total: total,
        strategy: _strategy,
        participantIds: _participants.toList(),
        values: {
          for (final entry in _splitValues.entries) entry.key: entry.value.text.trim(),
        },
      );
    } on ArgumentError {
      return {};
    }
  }

  Future<void> _submit(GroupModel group) async {
    if (!_formKey.currentState!.validate()) return;
    final total = _total(group.defaultCurrency);
    if (total == null || !total.isPositive) {
      setState(() => _error = 'Indica un importo maggiore di zero');
      return;
    }

    setState(() {
      _busy = true;
      _error = null;
    });

    try {
      await ref.read(expenseRepositoryProvider).create(
            groupId: widget.groupId,
            description: _description.text.trim(),
            total: total,
            date: _date,
            category: _category,
            payers: [(userId: _payerId!, amount: total)],
            strategy: _strategy,
            participants: _participants
                .map((id) => (
                      userId: id,
                      value: _strategy == 'EQUAL' ? null : _splitValues[id]?.text.trim(),
                    ))
                .toList(),
            idempotencyKey: _idempotencyKey,
          );

      ref.invalidate(groupExpensesProvider(widget.groupId));
      ref.invalidate(groupBalancesProvider(widget.groupId));
      ref.invalidate(suggestedSettlementsProvider(widget.groupId));
      ref.invalidate(dashboardProvider);
      if (mounted) context.pop();
    } on ApiException catch (e) {
      setState(() => _error = e.userMessage);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final group = ref.watch(groupProvider(widget.groupId));

    return Scaffold(
      appBar: AppBar(title: const Text('Nuova spesa')),
      body: group.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (error, _) => Center(child: Text('$error')),
        data: (data) => _buildForm(context, data),
      ),
    );
  }

  Widget _buildForm(BuildContext context, GroupModel group) {
    final me = ref.watch(sessionProvider).valueOrNull;
    _payerId ??= me?.id ?? group.members.first.user.id;
    if (_participants.isEmpty) {
      _participants.addAll(group.members.map((m) => m.user.id));
    }
    for (final member in group.members) {
      _splitValues.putIfAbsent(member.user.id, () => TextEditingController());
    }

    final currency = group.defaultCurrency;
    final preview = _preview(currency);
    final total = _total(currency);
    final balanced = total != null && SplitPreview.isBalanced(total, preview);

    return Form(
      key: _formKey,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          TextFormField(
            controller: _description,
            decoration: const InputDecoration(labelText: 'Descrizione'),
            validator: (v) => (v == null || v.trim().isEmpty) ? 'Serve una descrizione' : null,
          ),
          const SizedBox(height: 12),
          TextFormField(
            controller: _amount,
            decoration: InputDecoration(labelText: 'Importo', suffixText: currency),
            keyboardType: const TextInputType.numberWithOptions(decimal: true),
            onChanged: (_) => setState(() {}),
            validator: (v) =>
                (_total(currency)?.isPositive ?? false) ? null : 'Importo non valido',
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: DropdownButtonFormField<String>(
                  value: _category,
                  decoration: const InputDecoration(labelText: 'Categoria'),
                  items: const [
                    DropdownMenuItem(value: 'GENERAL', child: Text('Generale')),
                    DropdownMenuItem(value: 'FOOD_AND_DRINK', child: Text('Cibo e bevande')),
                    DropdownMenuItem(value: 'GROCERIES', child: Text('Spesa')),
                    DropdownMenuItem(value: 'TRANSPORT', child: Text('Trasporti')),
                    DropdownMenuItem(value: 'ACCOMMODATION', child: Text('Alloggio')),
                    DropdownMenuItem(value: 'ENTERTAINMENT', child: Text('Svago')),
                    DropdownMenuItem(value: 'UTILITIES', child: Text('Utenze')),
                  ],
                  onChanged: (value) => setState(() => _category = value ?? 'GENERAL'),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: InkWell(
                  onTap: () async {
                    final picked = await showDatePicker(
                      context: context,
                      initialDate: _date,
                      firstDate: DateTime(2020),
                      lastDate: DateTime.now().add(const Duration(days: 365)),
                    );
                    if (picked != null) setState(() => _date = picked);
                  },
                  child: InputDecorator(
                    decoration: const InputDecoration(labelText: 'Data'),
                    child: Text('${_date.day}/${_date.month}/${_date.year}'),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          DropdownButtonFormField<String>(
            value: _payerId,
            decoration: const InputDecoration(labelText: 'Ha anticipato'),
            items: group.members
                .map((m) => DropdownMenuItem(value: m.user.id, child: Text(m.user.name)))
                .toList(),
            onChanged: (value) => setState(() => _payerId = value),
          ),
          const SizedBox(height: 24),
          Text('Come dividere', style: Theme.of(context).textTheme.titleMedium),
          const SizedBox(height: 8),
          SegmentedButton<String>(
            segments: const [
              ButtonSegment(value: 'EQUAL', label: Text('Uguale')),
              ButtonSegment(value: 'SHARES', label: Text('Quote')),
              ButtonSegment(value: 'PERCENTAGE', label: Text('%')),
              ButtonSegment(value: 'EXACT_AMOUNTS', label: Text('Esatto')),
            ],
            selected: {_strategy},
            onSelectionChanged: (values) => setState(() => _strategy = values.first),
          ),
          const SizedBox(height: 12),
          ...group.members.map((member) {
            final id = member.user.id;
            final selected = _participants.contains(id);
            return Row(
              children: [
                Expanded(
                  child: CheckboxListTile(
                    dense: true,
                    contentPadding: EdgeInsets.zero,
                    value: selected,
                    title: Text(member.user.name),
                    subtitle: preview[id] != null ? Text(preview[id]!.format()) : null,
                    onChanged: (value) => setState(() {
                      if (value ?? false) {
                        _participants.add(id);
                      } else {
                        _participants.remove(id);
                      }
                    }),
                  ),
                ),
                if (_strategy != 'EQUAL' && selected)
                  SizedBox(
                    width: 90,
                    child: TextFormField(
                      controller: _splitValues[id],
                      decoration: InputDecoration(
                        isDense: true,
                        suffixText: _strategy == 'PERCENTAGE' ? '%' : null,
                      ),
                      keyboardType: const TextInputType.numberWithOptions(decimal: true),
                      onChanged: (_) => setState(() {}),
                    ),
                  ),
              ],
            );
          }),
          const SizedBox(height: 8),
          // L'anteprima e' calcolata in locale con lo stesso algoritmo del server, ma la
          // quota definitiva e' quella che arriva nella risposta.
          if (total != null && preview.isNotEmpty)
            Text(
              balanced
                  ? 'Le quote coprono esattamente ${total.format()}'
                  : 'Le quote non coprono il totale: correggi i valori',
              style: TextStyle(
                color: balanced
                    ? Theme.of(context).colorScheme.primary
                    : Theme.of(context).colorScheme.error,
              ),
            ),
          if (_error != null) ...[
            const SizedBox(height: 12),
            Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
          ],
          const SizedBox(height: 24),
          FilledButton(
            onPressed: (_busy || !balanced) ? null : () => _submit(group),
            child: const Text('Salva spesa'),
          ),
        ],
      ),
    );
  }
}
