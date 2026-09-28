import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:http/http.dart' as http;

import '../models/geocoding_result.dart';

class FleetApiException implements Exception {
  final String message;

  const FleetApiException(this.message);

  @override
  String toString() => message;
}

class FleetApiService {
  static const String baseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://192.168.29.91:8080',
  );

  final http.Client _client;
  static const String _sessionKey = 'smart_fleet_driver_session';
  static const FlutterSecureStorage _secureStorage = FlutterSecureStorage();
  static String? _accessToken;
  static Map<String, dynamic>? _savedSession;
  static void Function()? onUnauthorized;

  FleetApiService({http.Client? client}) : _client = client ?? http.Client();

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
