import 'package:intl/intl.dart';

/// Importo monetario lato client.
///
/// Gli importi viaggiano dal backend come stringa decimale e qui vengono tenuti in unita'
/// minori (centesimi) dentro un intero: il tipo `double` di Dart e' IEEE-754 e non
/// rappresenta esattamente i decimali, quindi un saldo calcolato con i double si scosta
/// dal saldo del server. In un'app di conti condivisi e' l'errore piu' visibile che ci sia.
class Money implements Comparable<Money> {
  const Money(this.minorUnits, this.currency);

  final int minorUnits;
  final String currency;

  /// Valute con un numero di decimali diverso da due. L'elenco copre i casi realistici;
  /// la verita' resta il server, che valida ogni importo con la scala corretta.
  static const Map<String, int> _decimalsByCurrency = {
    'JPY': 0,
    'KRW': 0,
    'VND': 0,
    'CLP': 0,
    'ISK': 0,
    'KWD': 3,
    'BHD': 3,
    'OMR': 3,
    'TND': 3,
  };

  static int decimalsOf(String currency) =>
      _decimalsByCurrency[currency.toUpperCase()] ?? 2;

  int get decimals => decimalsOf(currency);

  factory Money.zero(String currency) => Money(0, currency);

  /// Legge `{"amount": "120.00", "currency": "EUR"}`.
  factory Money.fromJson(Map<String, dynamic> json) =>
      Money.parse(json['amount'] as String, json['currency'] as String);

  factory Money.parse(String amount, String currency) {
    final decimals = decimalsOf(currency);
    final negative = amount.startsWith('-');
    final cleaned = negative ? amount.substring(1) : amount;
    final parts = cleaned.split('.');
    final whole = parts[0].isEmpty ? '0' : parts[0];
    final fraction = parts.length > 1 ? parts[1] : '';

    final padded = fraction.padRight(decimals, '0').substring(0, decimals);
    final value = int.parse('$whole$padded'.replaceAll(RegExp(r'^0+(?=\d)'), ''));
    return Money(negative ? -value : value, currency.toUpperCase());
  }

  Map<String, dynamic> toJson() => {'amount': toPlainString(), 'currency': currency};

  String toPlainString() {
    if (decimals == 0) return minorUnits.toString();
    final sign = minorUnits < 0 ? '-' : '';
    final absolute = minorUnits.abs().toString().padLeft(decimals + 1, '0');
    final split = absolute.length - decimals;
    return '$sign${absolute.substring(0, split)}.${absolute.substring(split)}';
  }

  /// Rappresentazione per l'utente, secondo il locale del dispositivo.
  String format({String? locale}) => NumberFormat.currency(
        locale: locale,
        name: currency,
        decimalDigits: decimals,
      ).format(minorUnits / _scale);

  num get _scale {
    var scale = 1;
    for (var i = 0; i < decimals; i++) {
      scale *= 10;
    }
    return scale;
  }

  bool get isZero => minorUnits == 0;
  bool get isPositive => minorUnits > 0;
  bool get isNegative => minorUnits < 0;

  Money operator +(Money other) {
    _requireSameCurrency(other);
    return Money(minorUnits + other.minorUnits, currency);
  }

  Money operator -(Money other) {
    _requireSameCurrency(other);
    return Money(minorUnits - other.minorUnits, currency);
  }

  Money operator -() => Money(-minorUnits, currency);

  Money get abs => Money(minorUnits.abs(), currency);

  /// Ripartizione con il metodo del resto maggiore, identica a quella del server.
  ///
  /// Serve solo per l'anteprima nel form: la quota che fa fede e' quella che il backend
  /// restituisce nella risposta. Se le due divergono, e' un difetto da correggere - non
  /// un'approssimazione accettabile.
  List<Money> allocate(List<num> weights) {
    final totalWeight = weights.fold<num>(0, (sum, w) => sum + w);
    if (totalWeight <= 0) {
      throw ArgumentError('La somma dei pesi deve essere positiva');
    }

    final exact = weights.map((w) => minorUnits * w / totalWeight).toList();
    final floors = exact.map((value) => value.floor()).toList();
    var remainder = minorUnits - floors.fold<int>(0, (sum, value) => sum + value);

    final order = List<int>.generate(weights.length, (i) => i)
      ..sort((a, b) {
        final fractionA = exact[a] - floors[a];
        final fractionB = exact[b] - floors[b];
        final byFraction = fractionB.compareTo(fractionA);
        return byFraction != 0 ? byFraction : a.compareTo(b);
      });

    for (var i = 0; i < remainder; i++) {
      floors[order[i]] += 1;
    }
    return floors.map((value) => Money(value, currency)).toList();
  }

  void _requireSameCurrency(Money other) {
    if (other.currency != currency) {
      throw ArgumentError('Operazione fra valute diverse: $currency e ${other.currency}');
    }
  }

  @override
  int compareTo(Money other) {
    _requireSameCurrency(other);
    return minorUnits.compareTo(other.minorUnits);
  }

  @override
  bool operator ==(Object other) =>
      other is Money && other.minorUnits == minorUnits && other.currency == currency;

  @override
  int get hashCode => Object.hash(minorUnits, currency);

  @override
  String toString() => '${toPlainString()} $currency';
}

/// Somma una lista di importi della stessa valuta.
Money sumMoney(Iterable<Money> amounts, String currency) =>
    amounts.fold(Money.zero(currency), (total, amount) => total + amount);
