import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Custodia dei token.
///
/// Il refresh token ha vita lunga: va nel Keychain su iOS e nel Keystore su Android,
/// mai in SharedPreferences, che e' leggibile su un dispositivo compromesso.
class TokenStorage {
  TokenStorage([FlutterSecureStorage? storage])
      : _storage = storage ??
            const FlutterSecureStorage(
              aOptions: AndroidOptions(encryptedSharedPreferences: true),
            );

  final FlutterSecureStorage _storage;

  static const _accessKey = 'access_token';
  static const _refreshKey = 'refresh_token';

  String? _cachedAccessToken;

  Future<void> save({required String accessToken, required String refreshToken}) async {
    _cachedAccessToken = accessToken;
    await _storage.write(key: _accessKey, value: accessToken);
    await _storage.write(key: _refreshKey, value: refreshToken);
  }

  /// L'access token viene tenuto anche in memoria: sta su ogni richiesta, e leggerlo
  /// dal Keystore a ogni chiamata costerebbe piu' della richiesta stessa.
  Future<String?> accessToken() async =>
      _cachedAccessToken ??= await _storage.read(key: _accessKey);

  Future<String?> refreshToken() => _storage.read(key: _refreshKey);

  Future<void> clear() async {
    _cachedAccessToken = null;
    await _storage.delete(key: _accessKey);
    await _storage.delete(key: _refreshKey);
  }
}
