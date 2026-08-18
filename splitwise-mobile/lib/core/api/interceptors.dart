import 'package:dio/dio.dart';
import 'package:uuid/uuid.dart';

import '../storage/token_storage.dart';

/// Aggiunge il token bearer e rinnova la sessione una sola volta su 401.
///
/// Il rinnovo e' serializzato con un `Future` condiviso: senza, otto richieste che scadono
/// insieme all'apertura dell'app farebbero otto refresh in parallelo, e le ultime sette
/// userebbero un refresh token gia' ruotato.
class AuthInterceptor extends Interceptor {
  AuthInterceptor({
    required this.tokenStorage,
    required this.dio,
    required this.onSessionExpired,
  });

  final TokenStorage tokenStorage;
  final Dio dio;
  final Future<void> Function() onSessionExpired;

  Future<bool>? _refreshInFlight;

  @override
  Future<void> onRequest(RequestOptions options, RequestInterceptorHandler handler) async {
    if (options.extra['skipAuth'] != true) {
      final token = await tokenStorage.accessToken();
      if (token != null) {
        options.headers['Authorization'] = 'Bearer $token';
      }
    }
    handler.next(options);
  }

  @override
  Future<void> onError(DioException error, ErrorInterceptorHandler handler) async {
    final isUnauthorized = error.response?.statusCode == 401;
    final alreadyRetried = error.requestOptions.extra['retriedAfterRefresh'] == true;

    if (!isUnauthorized || alreadyRetried || error.requestOptions.extra['skipAuth'] == true) {
      return handler.next(error);
    }

    final refreshed = await (_refreshInFlight ??= _refresh().whenComplete(() {
      _refreshInFlight = null;
    }));

    if (!refreshed) {
      await onSessionExpired();
      return handler.next(error);
    }

    final options = error.requestOptions..extra['retriedAfterRefresh'] = true;
    try {
      final response = await dio.fetch(options);
      handler.resolve(response);
    } on DioException catch (retryError) {
      handler.next(retryError);
    }
  }

  Future<bool> _refresh() async {
    final refreshToken = await tokenStorage.refreshToken();
    if (refreshToken == null) return false;

    try {
      final response = await dio.post<Map<String, dynamic>>(
        '/auth/refresh',
        data: {'refreshToken': refreshToken},
        options: Options(extra: {'skipAuth': true}),
      );
      final data = response.data!;
      await tokenStorage.save(
        accessToken: data['accessToken'] as String,
        refreshToken: data['refreshToken'] as String,
      );
      return true;
    } on DioException {
      return false;
    }
  }
}

/// Assegna una chiave di idempotenza a ogni scrittura.
///
/// La chiave viene generata sul dispositivo e riusata dai tentativi successivi della stessa
/// richiesta: e' cio' che rende sicuro il retry su rete instabile. Senza, la stessa cena
/// finirebbe registrata tre volte.
class IdempotencyInterceptor extends Interceptor {
  IdempotencyInterceptor([Uuid? uuid]) : _uuid = uuid ?? const Uuid();

  static const headerName = 'Idempotency-Key';

  final Uuid _uuid;

  @override
  void onRequest(RequestOptions options, RequestInterceptorHandler handler) {
    if (options.method.toUpperCase() == 'POST' && !options.headers.containsKey(headerName)) {
      options.headers[headerName] = _uuid.v4();
    }
    handler.next(options);
  }
}
