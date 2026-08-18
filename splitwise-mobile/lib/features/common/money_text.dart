import 'package:flutter/material.dart';

import '../../core/money/money.dart';

/// Importo colorato secondo il verso: verde a credito, rosso a debito, neutro a zero.
class MoneyText extends StatelessWidget {
  const MoneyText(this.amount, {super.key, this.signed = true, this.style});

  final Money amount;

  /// Se falso mostra il valore assoluto: utile quando il verso e' gia' nel testo
  /// ("devi a Marco 30,00 EUR").
  final bool signed;
  final TextStyle? style;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final color = amount.isZero
        ? scheme.onSurfaceVariant
        : amount.isPositive
            ? Colors.green.shade700
            : scheme.error;

    return Text(
      (signed ? amount : amount.abs).format(),
      style: (style ?? Theme.of(context).textTheme.bodyMedium)
          ?.copyWith(color: color, fontWeight: FontWeight.w600),
    );
  }
}

/// Elenco di importi in valute diverse, uno per riga: non vengono mai sommati fra loro.
class MoneyList extends StatelessWidget {
  const MoneyList(this.amounts, {super.key, this.emptyLabel = 'Sei in pari'});

  final List<Money> amounts;
  final String emptyLabel;

  @override
  Widget build(BuildContext context) {
    if (amounts.isEmpty) {
      return Text(emptyLabel, style: Theme.of(context).textTheme.bodyMedium);
    }
    return Column(
      crossAxisAlignment: CrossAxisAlignment.end,
      mainAxisSize: MainAxisSize.min,
      children: amounts.map((amount) => MoneyText(amount)).toList(),
    );
  }
}
