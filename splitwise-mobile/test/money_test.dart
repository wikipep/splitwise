import 'package:flutter_test/flutter_test.dart';
import 'package:splitwise_mobile/core/money/money.dart';
import 'package:splitwise_mobile/features/expenses/split_preview.dart';

/// Gli stessi casi limite dei test del backend.
///
/// L'anteprima delle quote e' l'unica logica di calcolo duplicata fra client e server: va
/// tenuta sotto gli stessi test, altrimenti la duplicazione diventa una fonte di divergenze
/// invece che un aiuto all'utente.
void main() {
  group('Money', () {
    test('legge e riscrive gli importi senza perdere precisione', () {
      final money = Money.parse('120.05', 'EUR');
      expect(money.minorUnits, 12005);
      expect(money.toPlainString(), '120.05');
    });

    test('gestisce gli importi negativi', () {
      final money = Money.parse('-10.50', 'EUR');
      expect(money.minorUnits, -1050);
      expect(money.toPlainString(), '-10.50');
      expect(money.isNegative, isTrue);
    });

    test('rispetta le valute senza decimali', () {
      final money = Money.parse('1000', 'JPY');
      expect(money.minorUnits, 1000);
      expect(money.toPlainString(), '1000');
    });

    test('ripartisce senza perdere centesimi', () {
      final shares = Money.parse('10.00', 'EUR').allocate([1, 1, 1]);
      expect(shares.map((s) => s.toPlainString()), ['3.34', '3.33', '3.33']);
      expect(sumMoney(shares, 'EUR'), Money.parse('10.00', 'EUR'));
    });
  });

  group('Anteprima delle quote', () {
    test('parti uguali', () {
      final shares = SplitPreview.compute(
        total: Money.parse('120.00', 'EUR'),
        strategy: 'EQUAL',
        participantIds: ['a', 'b', 'c'],
      );
      expect(shares['a']!.toPlainString(), '40.00');
      expect(SplitPreview.isBalanced(Money.parse('120.00', 'EUR'), shares), isTrue);
    });

    test('quote relative', () {
      final shares = SplitPreview.compute(
        total: Money.parse('120.00', 'EUR'),
        strategy: 'SHARES',
        participantIds: ['a', 'b', 'c'],
        values: {'a': '2', 'b': '1', 'c': '1'},
      );
      expect(shares['a']!.toPlainString(), '60.00');
      expect(shares['b']!.toPlainString(), '30.00');
      expect(shares['c']!.toPlainString(), '30.00');
    });

    test('importi esatti che non tornano risultano sbilanciati', () {
      final total = Money.parse('50.00', 'EUR');
      final shares = SplitPreview.compute(
        total: total,
        strategy: 'EXACT_AMOUNTS',
        participantIds: ['a', 'b'],
        values: {'a': '20.00', 'b': '29.99'},
      );
      expect(SplitPreview.isBalanced(total, shares), isFalse);
    });

    test('aggiustamento individuale', () {
      final shares = SplitPreview.compute(
        total: Money.parse('100.00', 'EUR'),
        strategy: 'ADJUSTMENT',
        participantIds: ['a', 'b', 'c'],
        values: {'a': '10.00', 'b': '0', 'c': '0'},
      );
      expect(shares['a']!.toPlainString(), '40.00');
      expect(shares['b']!.toPlainString(), '30.00');
    });
  });
}
