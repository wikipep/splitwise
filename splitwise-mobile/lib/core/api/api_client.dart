import 'package:dio/dio.dart';

import '../storage/token_storage.dart';
import 'api_exception.dart';
import 'interceptors.dart';

/// Client HTTP verso il backend.
///
/// Traduce ogni [DioException] in [ApiException]: il resto dell'app non deve conoscere Dio,
/// e sostituire la libreria HTTP non deve toccare le schermate.
class ApiClient {
  ApiClient({
    required String baseUrl,
    required this.tokenStorage,
    required Future<void> Function() onSessionExpired,
  }) : dio = Dio(BaseOptions(
          baseUrl: baseUrl,
          connectTimeout: const Duration(seconds: 10),
          receiveTimeout: const Duration(seconds: 20),
          contentType: 'application/json',
          // Gli errori li gestiamo noi, compresi 4xx con corpo problem+json.
          validateStatus: (status) => status != null && status < 400,
        )) {
    dio.interceptors.addAll([
      IdempotencyInterceptor(),
      AuthInterceptor(
        tokenStorage: tokenStorage,
        dio: dio,
        onSessionExpired: onSessionExpired,
      ),
    ]);
  }

  final Dio dio;
  final TokenStorage tokenStorage;

  Future<Map<String, dynamic>> get(String path, {Map<String, dynamic>? query}) =>
      _send(() => dio.get<Map<String, dynamic>>(path, queryParameters: query));

  Future<List<dynamic>> getList(String path, {Map<String, dynamic>? query}) async {
    try {
      final response = await dio.get<List<dynamic>>(path, queryParameters: query);
      return response.data ?? const [];
    } on DioException catch (error) {
      throw ApiException.fromDio(error);
    }
  }

  Future<Map<String, dynamic>> post(
    String path, {
    Object? body,
    String? idempotencyKey,
    bool skipAuth = false,
  }) =>
      _send(() => dio.post<Map<String, dynamic>>(
            path,
            data: body,
            options: Options(
              headers: idempotencyKey == null
                  ? null
                  : {IdempotencyInterceptor.headerName: idempotencyKey},
              extra: {'skipAuth': skipAuth},
            ),
          ));

  Future<Map<String, dynamic>> put(String path, {Object? body, required String ifMatch}) =>
      _send(() => dio.put<Map<String, dynamic>>(
            path,
            data: body,
            options: Options(headers: {'If-Match': '"$ifMatch"'}),
          ));

  Future<void> delete(String path) async {
    try {
      await dio.delete<void>(path);
    } on DioException catch (error) {
      throw ApiException.fromDio(error);
    }
  }

  Future<Map<String, dynamic>> _send(
    Future<Response<Map<String, dynamic>>> Function() request,
  ) async {
    try {
      final response = await request();
      return response.data ?? <String, dynamic>{};
    } on DioException catch (error) {
      throw ApiException.fromDio(error);
    }
  }
}
