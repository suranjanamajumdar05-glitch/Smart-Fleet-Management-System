import 'dart:async';
import 'dart:convert';


import 'package:flutter/foundation.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:http/http.dart' as http;

import '../models/geocoding_result.dart';
import '../screens/admin/admin_data.dart';

class FleetApiException implements Exception {
  final String message;

  const FleetApiException(this.message);

  @override
  String toString() => message;
}

class FleetApiService {
  static const String _configuredBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
  );

  static String get baseUrl {
    if (_configuredBaseUrl.isNotEmpty) return _configuredBaseUrl;
    // Flutter Web runs in the same browser/host as the local backend.
    if (kIsWeb) return 'http://localhost:8080';
    // Keep the existing LAN address for Driver builds on physical devices.
    return 'http://192.168.29.91:8080';
  }

  final http.Client _client;
  static const String _sessionKey = 'smart_fleet_driver_session';
  static const FlutterSecureStorage _secureStorage = FlutterSecureStorage();
  static String? _accessToken;
  static Map<String, dynamic>? _savedSession;
  static void Function()? onUnauthorized;

  FleetApiService({http.Client? client}) : _client = client ?? http.Client();

  static Map<String, String> get adminAuthorizationHeaders {
    final token = _accessToken;
    return token == null || token.isEmpty
        ? const <String, String>{}
        : <String, String>{'Authorization': 'Bearer $token'};
  }

  Future<Map<String, dynamic>?> restoreSession() async {
    final encoded = await _secureStorage.read(key: _sessionKey);
    if (encoded == null || encoded.isEmpty) return null;

    try {
      final decoded = jsonDecode(encoded);
      if (decoded is! Map<String, dynamic>) {
        await logout();
        return null;
      }
      final token = decoded['accessToken']?.toString();
      if (token == null || token.isEmpty) {
        await logout();
        return null;
      }
      _savedSession = Map<String, dynamic>.from(decoded);
      _accessToken = token;
      return Map<String, dynamic>.from(_savedSession!);
    } on FormatException {
      await logout();
      return null;
    }
  }

  Future<bool> hasSavedSession() async {
    return _accessToken != null ||
        (await _secureStorage.read(key: _sessionKey)) != null;
  }

  Future<void> logout() async {
    _accessToken = null;
    _savedSession = null;
    await _secureStorage.delete(key: _sessionKey);
  }

  Future<Map<String, dynamic>> login({
    required String username,
    required String password,
  }) async {
    final response = await _client
        .post(
          Uri.parse('$baseUrl/api/users/login'),
          headers: const {'Content-Type': 'application/json'},
          body: jsonEncode({'username': username, 'password': password}),
        )
        .timeout(const Duration(seconds: 15));

    final data = _decodeObject(response);
    if (response.statusCode < 200 ||
        response.statusCode >= 300 ||
        data['success'] != true) {
      throw FleetApiException(
        data['message']?.toString() ?? 'Login failed (${response.statusCode})',
      );
    }
    final token = data['accessToken']?.toString();
    if (token == null || token.isEmpty) {
      throw const FleetApiException(
        'The backend did not return a login token.',
      );
    }
    _accessToken = token;
    _savedSession = Map<String, dynamic>.from(data);
    try {
      await _secureStorage.write(
        key: _sessionKey,
        value: jsonEncode(_savedSession),
      );
    } catch (_) {
      await logout();
      throw const FleetApiException(
        'Could not securely save the session. Please try logging in again.',
      );
    }
    return data;
  }

  Map<String, String> get _authorizedHeaders {
    final token = _accessToken;
    if (token == null || token.isEmpty) {
      throw const FleetApiException('Please log in again.');
    }
    return {'Authorization': 'Bearer $token'};
  }

  Future<List<Map<String, dynamic>>> getVehicles() async {
    final response = await _client
        .get(Uri.parse('$baseUrl/api/vehicles'), headers: _authorizedHeaders)
        .timeout(const Duration(seconds: 15));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not load vehicles');
    }

    final decoded = jsonDecode(response.body);
    if (decoded is! List) {
      throw const FleetApiException('The vehicle response was not a list.');
    }
    return decoded
        .whereType<Map<String, dynamic>>()
        .where(
          (vehicle) => vehicle['status']?.toString().toUpperCase() == 'ACTIVE',
        )
        .toList();
  }

  Future<List<GeocodingResult>> searchLocations(String query) async {
    final uri = Uri.parse('$baseUrl/api/geocoding/search')
        .replace(queryParameters: {'q': query.trim()});
    final response = await _client
        .get(uri, headers: _authorizedHeaders)
        .timeout(const Duration(seconds: 15));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not search for that place');
    }
    final decoded = jsonDecode(response.body);
    if (decoded is! List) {
      throw const FleetApiException('The location response was not a list.');
    }
    return decoded
        .whereType<Map<String, dynamic>>()
        .map(GeocodingResult.fromJson)
        .toList();
  }

  Future<List<Map<String, dynamic>>> getDriverTrips(int driverId) async {
    final response = await _client
        .get(
          Uri.parse('$baseUrl/api/trips/driver/$driverId'),
          headers: _authorizedHeaders,
        )
        .timeout(const Duration(seconds: 15));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not load the driver trips');
    }
    final decoded = jsonDecode(response.body);
    if (decoded is! List) {
      throw const FleetApiException('The trips response was not a list.');
    }
    return decoded.whereType<Map<String, dynamic>>().toList();
  }

  Future<Map<String, dynamic>> assignVehicleByQr({
    required int driverId,
    required int vehicleId,
    required String qrIdentifier,
  }) async {
    final uri = Uri.parse('$baseUrl/api/assignments/qr').replace(
      queryParameters: {
        'driverId': '$driverId',
        'vehicleId': '$vehicleId',
        'qrIdentifier': qrIdentifier,
      },
    );
    final response = await _client
        .post(uri, headers: _authorizedHeaders)
        .timeout(const Duration(seconds: 15));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'The QR code could not be verified');
    }
    return _decodeObject(response);
  }

  Future<Map<String, dynamic>> startTrip({
    required int assignmentId,
    required String origin,
    required double originLatitude,
    required double originLongitude,
    required String destination,
    required double destinationLatitude,
    required double destinationLongitude,
  }) async {
    final uri = Uri.parse('$baseUrl/api/trips/start').replace(
      queryParameters: {
        'assignmentId': '$assignmentId',
        'origin': origin,
        'originLatitude': '$originLatitude',
        'originLongitude': '$originLongitude',
        'destination': destination,
        'destinationLatitude': '$destinationLatitude',
        'destinationLongitude': '$destinationLongitude',
      },
    );
    final response = await _client
        .post(uri, headers: _authorizedHeaders)
        .timeout(const Duration(seconds: 45));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'The trip could not be started');
    }
    return _decodeObject(response);
  }

  Future<void> uploadStartDashboard({
    required int tripId,
    required String imagePath,
    required double latitude,
    required double longitude,
  }) async {
    final request =
        http.MultipartRequest('POST', Uri.parse('$baseUrl/api/evidence/upload'))
          ..fields['tripId'] = '$tripId'
          ..fields['evidenceType'] = 'START_DASHBOARD'
          ..fields['latitude'] = '$latitude'
          ..fields['longitude'] = '$longitude'
          ..headers.addAll(_authorizedHeaders)
          ..files.add(await http.MultipartFile.fromPath('file', imagePath));

    final streamed = await request.send().timeout(const Duration(seconds: 45));
    final response = await http.Response.fromStream(streamed);
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not upload the start photo');
    }
  }

  Future<void> recordGps({
    required int tripId,
    required double latitude,
    required double longitude,
    double? speedKmh,
  }) async {
    final query = <String, String>{
      'tripId': '$tripId',
      'latitude': '$latitude',
      'longitude': '$longitude',
      if (speedKmh != null) 'speedKmh': '$speedKmh',
    };
    final response = await _client
        .post(
          Uri.parse('$baseUrl/api/gps').replace(queryParameters: query),
          headers: _authorizedHeaders,
        )
        .timeout(const Duration(seconds: 15));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(
        response,
        'Could not record the truck location',
      );
    }
  }

  Future<bool> checkDestination({
    required int tripId,
    required double latitude,
    required double longitude,
  }) async {
    final uri = Uri.parse('$baseUrl/api/trips/$tripId/destination-check')
        .replace(
          queryParameters: {'latitude': '$latitude', 'longitude': '$longitude'},
        );
    final response = await _client
        .get(uri, headers: _authorizedHeaders)
        .timeout(const Duration(seconds: 15));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not check the destination');
    }
    return response.body.trim().toLowerCase() == 'true';
  }

  Future<Map<String, dynamic>> endTrip({
    required int tripId,
    required double latitude,
    required double longitude,
  }) async {
    final uri = Uri.parse('$baseUrl/api/trips/$tripId/end').replace(
      queryParameters: {'latitude': '$latitude', 'longitude': '$longitude'},
    );
    final response = await _client
        .post(uri, headers: _authorizedHeaders)
        .timeout(const Duration(seconds: 30));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not end the trip');
    }
    return _decodeObject(response);
  }

  Future<void> uploadEndDashboard({
    required int tripId,
    required String imagePath,
    required double latitude,
    required double longitude,
  }) async {
    await _uploadDashboard(
      tripId: tripId,
      evidenceType: 'END_DASHBOARD',
      imagePath: imagePath,
      latitude: latitude,
      longitude: longitude,
    );
  }

  Future<void> _uploadDashboard({
    required int tripId,
    required String evidenceType,
    required String imagePath,
    required double latitude,
    required double longitude,
  }) async {
    final request =
        http.MultipartRequest('POST', Uri.parse('$baseUrl/api/evidence/upload'))
          ..fields['tripId'] = '$tripId'
          ..fields['evidenceType'] = evidenceType
          ..fields['latitude'] = '$latitude'
          ..fields['longitude'] = '$longitude'
          ..headers.addAll(_authorizedHeaders)
          ..files.add(await http.MultipartFile.fromPath('file', imagePath));
    final streamed = await request.send().timeout(const Duration(seconds: 45));
    final response = await http.Response.fromStream(streamed);
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(
        response,
        'Could not upload the dashboard photo',
      );
    }
  }

  Future<void> completeTrip(int tripId) async {
    final response = await _client
        .post(
          Uri.parse('$baseUrl/api/trips/$tripId/complete'),
          headers: _authorizedHeaders,
        )
        .timeout(const Duration(seconds: 20));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw await _responseError(response, 'Could not complete the trip');
    }
  }

  Map<String, dynamic> _decodeObject(http.Response response) {
    try {
      final decoded = jsonDecode(response.body);
      if (decoded is Map<String, dynamic>) return decoded;
    } on FormatException {
      // Use the HTTP status below when the server does not return JSON.
    }
    throw FleetApiException(
      'The server returned an unreadable response (${response.statusCode}).',
    );
  }

  Future<FleetApiException> _responseError(
    http.Response response,
    String fallback,
  ) async {
    if (response.statusCode == 401) {
      await logout();
      onUnauthorized?.call();
      return const FleetApiException(
        'Your session has expired. Please sign in again.',
      );
    }
    if (response.statusCode == 403) {
      final message = _serverMessage(response.body);
      return FleetApiException(
        message ?? 'You do not have permission to perform this action (403).',
      );
    }
    if (response.statusCode >= 500) {
      return FleetApiException('$fallback. Please try again later.');
    }
    try {
      final decoded = jsonDecode(response.body);
      if (decoded is Map<String, dynamic>) {
        for (final key in ['message', 'error', 'detail']) {
          final value = decoded[key]?.toString();
          if (value != null && value.isNotEmpty) {
            return FleetApiException(value);
          }
        }
      }
    } on FormatException {
      // Spring may return a plain-text error body.
    }
    final body = response.body.trim();
    return FleetApiException(
      body.isEmpty ? '$fallback (${response.statusCode})' : '$fallback: $body',
    );
  }

  String? _serverMessage(String body) {
    try {
      final decoded = jsonDecode(body);
      if (decoded is! Map<String, dynamic>) return null;
      for (final key in ['detail', 'message', 'error']) {
        final value = decoded[key];
        if (value is Map<String, dynamic>) {
          final code = value['code']?.toString();
          final message = value['message']?.toString();
          if (message != null && message.isNotEmpty) {
            return code == null || code.isEmpty ? message : '$code: $message';
          }
        }
        if (value is String &&
            value.isNotEmpty &&
            value.toLowerCase() != 'forbidden') {
          return value;
        }
      }
      final code = decoded['code']?.toString();
      final message = decoded['message']?.toString();
      if (message != null && message.isNotEmpty) {
        return code == null || code.isEmpty ? message : '$code: $message';
      }
    } on FormatException {
      return null;
    }
    return null;
  }

  void close() => _client.close();
}


class ApiException implements Exception {
  const ApiException(this.message, {this.statusCode});

  final String message;
  final int? statusCode;

  @override
  String toString() => message;
}

class ApiService {
  ApiService._();

  static final http.Client _client = http.Client();
  static String get baseUrl => FleetApiService.baseUrl;
  static Map<String, String> get adminAuthorizationHeaders =>
      FleetApiService.adminAuthorizationHeaders;

  static Uri _uri(String path, [Map<String, String>? query]) {
    final normalized = baseUrl.endsWith('/') ? baseUrl : '$baseUrl/';
    return Uri.parse(normalized)
        .resolve(path.replaceFirst(RegExp(r'^/'), ''))
        .replace(queryParameters: query);
  }

  static Future<dynamic> _request(
    String method,
    String path, {
    Map<String, String>? query,
    Object? body,
  }) async {
    final uri = _uri(path, query);
    final headers = <String, String>{'Accept': 'application/json', ...FleetApiService.adminAuthorizationHeaders};
    if (body != null) headers['Content-Type'] = 'application/json';
    try {
      final response = await switch (method) {
        'GET' =>
          _client
              .get(uri, headers: headers)
              .timeout(const Duration(seconds: 15)),
        'POST' =>
          _client
              .post(uri, headers: headers, body: jsonEncode(body))
              .timeout(const Duration(seconds: 15)),
        'PUT' =>
          _client
              .put(uri, headers: headers, body: jsonEncode(body))
              .timeout(const Duration(seconds: 15)),
        'PATCH' =>
          _client
              .patch(uri, headers: headers)
              .timeout(const Duration(seconds: 15)),
        'DELETE' =>
          _client
              .delete(uri, headers: headers)
              .timeout(const Duration(seconds: 15)),
        _ => throw ArgumentError.value(
          method,
          'method',
          'Unsupported HTTP method',
        ),
      };

      if (response.statusCode < 200 || response.statusCode >= 300) {
        throw ApiException(
          _errorMessage(response.statusCode, response.body),
          statusCode: response.statusCode,
        );
      }
      if (response.body.trim().isEmpty) return null;
      return jsonDecode(response.body);
    } on ApiException {
      rethrow;
    } on TimeoutException {
      throw const ApiException(
        'The backend did not respond in time. Check that it is running and retry.',
      );
    } on http.ClientException {
      throw const ApiException(
        'Could not reach the backend. Check that it is running and that the API URL is correct.',
      );
    } on FormatException {
      throw const ApiException('The backend returned an unexpected response.');
    }
  }

  static String _errorMessage(int status, String body) {
    var detail = '';
    try {
      final decoded = jsonDecode(body);
      if (decoded is Map<String, dynamic>) {
        detail =
            (decoded['detail'] ?? decoded['message'] ?? decoded['error'])
                ?.toString() ??
            '';
      }
    } on FormatException {
      // Keep non-JSON server responses out of the UI.
    }
    switch (status) {
      case 400:
        return detail.isEmpty ? 'The submitted data is invalid.' : detail;
      case 401:
        return 'Your session is not authorized. Please sign in again.';
      case 403:
        return 'You do not have permission to perform this action.';
      case 404:
        return detail.isEmpty ? 'The requested record was not found.' : detail;
      case 413:
        return detail.isEmpty ? 'PDF files must be 10 MB or smaller.' : detail;
      case 409:
        return detail.isEmpty
            ? 'This record conflicts with existing data.'
            : detail;
      case 503:
        return detail.isEmpty
            ? 'The Vehicle Documents database migration has not been applied yet.'
            : detail;
      default:
        if (status >= 500) {
          return 'The backend encountered an error. Please retry later.';
        }
        return detail.isEmpty ? 'The request failed (HTTP $status).' : detail;
    }
  }

  static Map<String, dynamic> _asMap(dynamic value, String operation) {
    if (value is Map<String, dynamic>) return value;
    throw ApiException('The backend returned unexpected data for $operation.');
  }

  static List<dynamic> _asList(dynamic value, String operation) {
    if (value is List<dynamic>) return value;
    throw ApiException('The backend returned unexpected data for $operation.');
  }

  static Future<AdminDashboardMetrics> getDashboard() async =>
      AdminDashboardMetrics.fromJson(
        _asMap(await _request('GET', '/api/admin/dashboard'), 'dashboard'),
      );

  static Future<List<FleetQrCode>> getQrCodes() async =>
      _asList(await _request('GET', '/api/vehicle-qr'), 'vehicle QR codes')
          .map((json) => FleetQrCode.fromJson(_asMap(json, 'vehicle QR codes')))
          .toList();

  static Future<List<FleetVehicle>> getVehicles() async {
    final json = _asList(await _request('GET', '/api/vehicles'), 'vehicles');
    final qrCodes = await getQrCodes();
    final qrByVehicle = {
      for (final qr in qrCodes)
        if (qr.vehicleId != null) qr.vehicleId!: qr.qrIdentifier,
    };
    return json.map((item) {
      final vehicle = FleetVehicle.fromJson(_asMap(item, 'vehicles'));
      return vehicle.withQrId(qrByVehicle[vehicle.id] ?? '');
    }).toList();
  }

  static Future<FleetVehicle> getVehicle(int id) async {
    final vehicle = FleetVehicle.fromJson(
      _asMap(await _request('GET', '/api/vehicles/$id'), 'vehicle details'),
    );
    final qrCodes = await getQrCodes();
    final matchingCodes = qrCodes
        .where((item) => item.vehicleId == id)
        .toList();
    final qr = matchingCodes.isEmpty ? null : matchingCodes.first;
    return vehicle.withQrId(qr?.qrIdentifier ?? '');
  }

  static Future<FleetVehicle> createVehicle(Map<String, dynamic> body) async =>
      FleetVehicle.fromJson(
        _asMap(await _request('POST', '/api/vehicles', body: body), 'vehicle'),
      );

  static Future<FleetVehicle> updateVehicle(
    int id,
    Map<String, dynamic> body,
  ) async => FleetVehicle.fromJson(
    _asMap(await _request('PUT', '/api/vehicles/$id', body: body), 'vehicle'),
  );

  static Future<FleetVehicle> setVehicleStatus(int id, String status) async =>
      FleetVehicle.fromJson(
        _asMap(
          await _request(
            'PATCH',
            '/api/vehicles/$id/status',
            query: {'status': status},
          ),
          'vehicle status',
        ),
      );

  static Future<void> deleteVehicle(int id) async {
    await _request('DELETE', '/api/vehicles/$id');
  }

  static Future<FleetQrCode> createQrCode({
    required int vehicleId,
    required String qrIdentifier,
  }) async => FleetQrCode.fromJson(
    _asMap(
      await _request(
        'POST',
        '/api/vehicle-qr',
        query: {'vehicleId': '$vehicleId', 'qrIdentifier': qrIdentifier},
      ),
      'vehicle QR code',
    ),
  );

  static Future<List<FleetDriver>> getDrivers() async => _asList(
    await _request('GET', '/api/drivers'),
    'drivers',
  ).map((json) => FleetDriver.fromJson(_asMap(json, 'drivers'))).toList();

  static Future<List<DriverUserOption>> getAvailableDriverUsers() async =>
      _asList(
            await _request('GET', '/api/drivers/available-users'),
            'available driver accounts',
          )
          .map(
            (json) => DriverUserOption.fromJson(
              _asMap(json, 'available driver accounts'),
            ),
          )
          .toList();

  static Future<FleetDriver> createDriver({
    required int userId,
    required Map<String, dynamic> details,
  }) async => FleetDriver.fromJson(
    _asMap(
      await _request(
        'POST',
        '/api/drivers',
        query: {'userId': '$userId'},
        body: details,
      ),
      'created driver',
    ),
  );

  static Future<FleetDriver> createDriverWithAccount({
    required String username,
    required String password,
    required Map<String, dynamic> details,
  }) async => FleetDriver.fromJson(
    _asMap(
      await _request(
        'POST',
        '/api/drivers/with-account',
        body: {'username': username, 'password': password, 'driver': details},
      ),
      'created driver and login account',
    ),
  );

  static Future<List<FleetTrip>> getTripHistory() async => _asList(
    await _request('GET', '/api/admin/trips/history'),
    'trip history',
  ).map((json) => FleetTrip.fromJson(_asMap(json, 'trip history'))).toList();

  static Future<List<AdminEvidenceRecord>> getAdminEvidence() async => _asList(
    await _request('GET', '/api/admin/evidence'),
    'admin evidence',
  ).map((json) => AdminEvidenceRecord.fromJson(_asMap(json, 'admin evidence'))).toList();

  static Future<List<FuelAnomalyRecord>> getFuelAnomalies() async => _asList(
    await _request('GET', '/api/admin/fuel-anomalies'),
    'fuel anomalies',
  ).map((json) => FuelAnomalyRecord.fromJson(_asMap(json, 'fuel anomalies'))).toList();

  static Future<List<AdminAlertRecord>> getAdminAlerts() async => _asList(
    await _request('GET', '/api/admin/alerts'),
    'admin alerts',
  ).map((json) => AdminAlertRecord.fromJson(_asMap(json, 'admin alerts'))).toList();

  static String evidenceImageUrl(String fileUrl) => _uri(fileUrl).toString();

  static Future<List<FleetVehicle>> getDocumentVehicles() async => _asList(
    await _request('GET', '/api/vehicles'),
    'vehicles',
  ).map((json) => FleetVehicle.fromJson(_asMap(json, 'vehicles'))).toList();

  static Future<List<CarDocumentMetadata>> getCarDocuments(
    int vehicleId,
  ) async =>
      _asList(
            await _request('GET', '/api/vehicles/$vehicleId/documents'),
            'vehicle documents',
          )
          .map(
            (json) =>
                CarDocumentMetadata.fromJson(_asMap(json, 'vehicle documents')),
          )
          .toList();

  static String carDocumentPdfUrl(int vehicleId, CarDocumentType type) =>
      _uri('/api/vehicles/$vehicleId/documents/${type.code}/content')
          .toString();

  static Map<String, String> get carDocumentPdfHeaders {
    final authorization = FleetApiService.adminAuthorizationHeaders;
    if (!authorization.containsKey('Authorization')) {
      throw const ApiException('Please sign in again to view vehicle documents.');
    }
    return <String, String>{
      ...authorization,
      'Accept': 'application/pdf',
    };
  }

  static Future<CarDocumentMetadata> uploadCarDocument({
    required int vehicleId,
    required CarDocumentType type,
    required String fileName,
    required Uint8List bytes,
  }) async {
    final request = http.MultipartRequest(
      'PUT',
      _uri('/api/vehicles/$vehicleId/documents/${type.code}'),
    )..headers.addAll(FleetApiService.adminAuthorizationHeaders);
    request.headers['Accept'] = 'application/json';
    request.files.add(
      http.MultipartFile.fromBytes('file', bytes, filename: fileName),
    );
    try {
      final streamed = await _client
          .send(request)
          .timeout(const Duration(seconds: 30));
      final response = await http.Response.fromStream(streamed)
          .timeout(const Duration(seconds: 15));
      if (response.statusCode < 200 || response.statusCode >= 300) {
        throw ApiException(
          _errorMessage(response.statusCode, response.body),
          statusCode: response.statusCode,
        );
      }
      return CarDocumentMetadata.fromJson(
        _asMap(jsonDecode(response.body), 'uploaded vehicle document'),
      );
    } on ApiException {
      rethrow;
    } on TimeoutException {
      throw const ApiException(
        'The upload took too long. Check the backend and retry.',
      );
    } on http.ClientException {
      throw const ApiException(
        'Could not reach the backend. Check that it is running and that the API URL is correct.',
      );
    }
  }
}
