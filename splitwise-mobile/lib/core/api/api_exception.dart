import 'package:dio/dio.dart';

/// Errore applicativo ricostruito dal corpo `application/problem+json` (RFC 9457).
///
/// Il campo su cui ramificare e' [code], non il messaggio: il testo e' localizzabile e puo'
/// cambiare, il codice fa parte del contratto dell'API.
class ApiException implements Exception {
  ApiException({
    required this.code,
    required this.message,
    required this.status,
    this.fieldErrors = const {},
  });

  final String code;
  final String message;
  final int status;
  final Map<String, String> fieldErrors;

  factory ApiException.fromDio(DioException error) {
    final response = error.response;
    final data = response?.data;

    if (data is Map<String, dynamic>) {
      final fieldErrors = <String, String>{};
      final errors = data['errors'];
      if (errors is List) {
        for (final entry in errors) {
          if (entry is Map && entry['field'] != null) {
            fieldErrors[entry['field'].toString()] = entry['message']?.toString() ?? '';
          }
        }
      }
      return ApiException(
        code: (data['code'] ?? 'unknown-error').toString(),
        message: (data['detail'] ?? data['title'] ?? 'Errore imprevisto').toString(),
        status: response?.statusCode ?? 0,
        fieldErrors: fieldErrors,
      );
    }

    final offline = error.type == DioExceptionType.connectionError ||
        error.type == DioExceptionType.connectionTimeout;
    return ApiException(
      code: offline ? 'network-unavailable' : 'unknown-error',
      message: offline
          ? 'Nessuna connessione: riprova quando la rete torna disponibile'
          : 'Errore imprevisto',
      status: response?.statusCode ?? 0,
    );
  }

  bool get isVersionConflict => code == 'version-conflict';
  bool get isUnauthorized => status == 401;
  bool get isOffline => code == 'network-unavailable';

  /// Testo pronto da mostrare, con qualche caso tradotto in linguaggio d'uso.
  String get userMessage => switch (code) {
        'payers-sum-mismatch' =>
          'La somma di quanto hanno anticipato i partecipanti non corrisponde al totale.',
        'splits-sum-mismatch' => 'La somma delle quote non corrisponde al totale.',
        'invalid-split-input' => 'I valori della suddivisione non sono coerenti.',
        'currency-mismatch' => 'Non e\' possibile mescolare valute diverse nella stessa spesa.',
        'member-has-outstanding-balance' =>
          'Il membro ha ancora un saldo aperto: va prima chiuso il conto.',
        'version-conflict' =>
          'Qualcuno ha modificato questa spesa nel frattempo: ricarica e riprova.',
        'invalid-credentials' => 'Email o password non corretti.',
        'email-already-registered' => 'Esiste gia\' un account con questa email.',
        _ => message,
      };

  @override
  String toString() => 'ApiException($code, $status): $message';
}
