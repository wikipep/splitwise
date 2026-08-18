import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../core/api/api_exception.dart';
import '../../core/providers.dart';

class GroupCreatePage extends ConsumerStatefulWidget {
  const GroupCreatePage({super.key});

  @override
  ConsumerState<GroupCreatePage> createState() => _GroupCreatePageState();
}

class _GroupCreatePageState extends ConsumerState<GroupCreatePage> {
  final _formKey = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _invites = <({TextEditingController name, TextEditingController email})>[];

  String _type = 'TRIP';
  String _currency = 'EUR';
  bool _simplifyDebts = true;
  bool _busy = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _addInviteRow();
  }

  @override
  void dispose() {
    _name.dispose();
    for (final invite in _invites) {
      invite.name.dispose();
      invite.email.dispose();
    }
    super.dispose();
  }

  void _addInviteRow() => setState(() => _invites
      .add((name: TextEditingController(), email: TextEditingController())));

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });

    try {
      final group = await ref.read(groupRepositoryProvider).create(
            name: _name.text.trim(),
            type: _type,
            currency: _currency,
            simplifyDebts: _simplifyDebts,
            invites: _invites
                .where((i) => i.email.text.trim().isNotEmpty)
                .map((i) => (name: i.name.text.trim(), email: i.email.text.trim()))
                .toList(),
          );
      ref.invalidate(dashboardProvider);
      if (mounted) context.go('/groups/${group.id}');
    } on ApiException catch (e) {
      setState(() => _error = e.userMessage);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Nuovo gruppo')),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextFormField(
              controller: _name,
              decoration: const InputDecoration(labelText: 'Nome del gruppo'),
              validator: (v) => (v == null || v.trim().isEmpty) ? 'Indica un nome' : null,
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: DropdownButtonFormField<String>(
                    value: _type,
                    decoration: const InputDecoration(labelText: 'Tipo'),
                    items: const [
                      DropdownMenuItem(value: 'TRIP', child: Text('Viaggio')),
                      DropdownMenuItem(value: 'HOME', child: Text('Casa')),
                      DropdownMenuItem(value: 'COUPLE', child: Text('Coppia')),
                      DropdownMenuItem(value: 'OTHER', child: Text('Altro')),
                    ],
                    onChanged: (value) => setState(() => _type = value ?? 'OTHER'),
                  ),
                ),
                const SizedBox(width: 12),
                SizedBox(
                  width: 110,
                  child: DropdownButtonFormField<String>(
                    value: _currency,
                    decoration: const InputDecoration(labelText: 'Valuta'),
                    items: const ['EUR', 'USD', 'GBP', 'CHF', 'JPY']
                        .map((c) => DropdownMenuItem(value: c, child: Text(c)))
                        .toList(),
                    onChanged: (value) => setState(() => _currency = value ?? 'EUR'),
                  ),
                ),
              ],
            ),
            SwitchListTile(
              value: _simplifyDebts,
              onChanged: (value) => setState(() => _simplifyDebts = value),
              title: const Text('Semplifica i debiti'),
              subtitle: const Text(
                'Riduce il numero di pagamenti necessari senza cambiare quanto ciascuno '
                'incassa o sborsa. Opera separatamente per ogni valuta.',
              ),
            ),
            const SizedBox(height: 8),
            Text('Partecipanti', style: Theme.of(context).textTheme.titleMedium),
            const Padding(
              padding: EdgeInsets.only(top: 4, bottom: 8),
              child: Text(
                'Chi non ha ancora un account puo\' essere invitato per email: comparira\' '
                'nelle spese fin da subito.',
              ),
            ),
            ..._invites.map((invite) => Padding(
                  padding: const EdgeInsets.only(bottom: 8),
                  child: Row(
                    children: [
                      Expanded(
                        child: TextFormField(
                          controller: invite.name,
                          decoration: const InputDecoration(labelText: 'Nome'),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        flex: 2,
                        child: TextFormField(
                          controller: invite.email,
                          decoration: const InputDecoration(labelText: 'Email'),
                          keyboardType: TextInputType.emailAddress,
                          validator: (value) {
                            if (value == null || value.trim().isEmpty) return null;
                            return value.contains('@') ? null : 'Email non valida';
                          },
                        ),
                      ),
                    ],
                  ),
                )),
            TextButton.icon(
              onPressed: _addInviteRow,
              icon: const Icon(Icons.add),
              label: const Text('Aggiungi partecipante'),
            ),
            if (_error != null) ...[
              const SizedBox(height: 12),
              Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
            ],
            const SizedBox(height: 24),
            FilledButton(
              onPressed: _busy ? null : _submit,
              child: const Text('Crea gruppo'),
            ),
          ],
        ),
      ),
    );
  }
}
