import '../../core/money/money.dart';

/// Anteprima delle quote mostrata nel form mentre l'utente compila.
///
/// Riproduce la logica del server, incluso il metodo del resto maggiore. La verita' resta
/// pero' la risposta del backend: qui si mostra un'anteprima per dare riscontro immediato,
/// non si decide nulla. Se anteprima e risposta divergono, e' un difetto da correggere in
/// una delle due implementazioni - vanno tenute coperte dagli stessi casi di test.
class SplitPreview {
  static Map<String, Money> compute({
    required Money total,
    required String strategy,
    required List<String> participantIds,
    Map<String, String> values = const {},
  }) {
    if (participantIds.isEmpty) return {};

    // Ordinamento per identificativo: e' lo stesso criterio del server, quindi il centesimo
    // di resto finisce alla stessa persona in entrambe le implementazioni.
    final ordered = [...participantIds]..sort();

    switch (strategy) {
      case 'EQUAL':
        return _zip(ordered, total.allocate(List.filled(ordered.length, 1)));

      case 'SHARES':
      case 'PERCENTAGE':
        final weights = ordered
            .map((id) => num.tryParse(values[id] ?? '0') ?? 0)
            .toList();
        if (weights.every((w) => w <= 0)) return {};
        return _zip(ordered, total.allocate(weights));

      case 'EXACT_AMOUNTS':
        return {
          for (final id in ordered)
            id: Money.parse(values[id] ?? '0', total.currency),
        };

      case 'ADJUSTMENT':
        final adjustments = {
          for (final id in ordered)
            id: Money.parse(values[id] ?? '0', total.currency),
        };
        final adjustmentTotal = sumMoney(adjustments.values, total.currency);
        final remainder = total - adjustmentTotal;
        if (remainder.isNegative) return {};
        final base = remainder.allocate(List.filled(ordered.length, 1));
        return {
          for (var i = 0; i < ordered.length; i++)
            ordered[i]: base[i] + adjustments[ordered[i]]!,
        };

      default:
        return {};
    }
  }

  /// Vero quando le quote coprono esattamente il totale: e' la condizione che il pulsante
  /// di salvataggio deve rispettare per non far partire una richiesta destinata a 422.
  static bool isBalanced(Money total, Map<String, Money> shares) =>
      shares.isNotEmpty && sumMoney(shares.values, total.currency) == total;

  static Map<String, Money> _zip(List<String> ids, List<Money> amounts) => {
        for (var i = 0; i < ids.length; i++) ids[i]: amounts[i],
      };
}
