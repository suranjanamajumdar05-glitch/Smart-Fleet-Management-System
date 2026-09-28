import 'dart:async';
import 'dart:io';

import 'package:camera/camera.dart';
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:geolocator/geolocator.dart';
import 'package:latlong2/latlong.dart';

import '../services/api_service.dart';
import 'camera_screen.dart';
import 'driver_screen.dart';
import 'login_screen.dart';

class TripTrackingScreen extends StatefulWidget {
  final Map<String, dynamic> trip;
  final CameraDescription camera;

  const TripTrackingScreen({
    super.key,
    required this.trip,
    required this.camera,
  });

  @override
  State<TripTrackingScreen> createState() => _TripTrackingScreenState();
}

class _TripTrackingScreenState extends State<TripTrackingScreen> {
  final FleetApiService _api = FleetApiService();
  StreamSubscription<Position>? _positionSubscription;
  Position? _currentPosition;
  String? _trackingError;
  String? _endDashboardImagePath;
  bool _destinationReached = false;
  bool _tripEnded = false;
  bool _endingTrip = false;
  bool _processingLocation = false;
  bool _uploadingEndEvidence = false;
  bool _endEvidenceUploaded = false;

  int get _tripId => (widget.trip['tripId'] as num).toInt();
  LatLng get _origin => LatLng(
    (widget.trip['originLatitude'] as num).toDouble(),
    (widget.trip['originLongitude'] as num).toDouble(),
  );
  LatLng get _destination => LatLng(
    (widget.trip['destinationLatitude'] as num).toDouble(),
    (widget.trip['destinationLongitude'] as num).toDouble(),
  );
  List<LatLng> get _routePoints =>
      _decodePolyline(widget.trip['routePolyline']?.toString());

  @override
  void initState() {
    super.initState();
    _tripEnded =
        widget.trip['status']?.toString().toUpperCase() ==
        'AWAITING_END_EVIDENCE';
    _startGpsTracking();
  }

  @override
  void dispose() {
    _positionSubscription?.cancel();
    _api.close();
    super.dispose();
  }

  Future<void> _startGpsTracking() async {
    try {
      if (!await Geolocator.isLocationServiceEnabled()) {
        throw const FleetApiException('Turn on Location on your phone.');
      }
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        throw const FleetApiException(
          'Location permission is required. Enable it in app settings if it was blocked.',
        );
      }
      final firstPosition = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: Duration(seconds: 30),
        ),
      );
      await _handlePosition(firstPosition);
      _positionSubscription =
          Geolocator.getPositionStream(
            locationSettings: AndroidSettings(
              accuracy: LocationAccuracy.high,
              distanceFilter: 20,
              intervalDuration: Duration(seconds: 15),
            ),
          ).listen(
            _handlePosition,
            onError: (Object error) {
              if (mounted) {
                setState(() => _trackingError = 'GPS update failed: $error');
              }
            },
          );
    } catch (error) {
      if (mounted) setState(() => _trackingError = error.toString());
    }
  }

  Future<void> _handlePosition(Position position) async {
    if (_processingLocation) return;
    if (_tripEnded) {
      if (mounted) setState(() => _currentPosition = position);
      return;
    }
    _processingLocation = true;
    if (mounted) {
      setState(() {
        _currentPosition = position;
        _trackingError = null;
      });
    }
    try {
      await _api.recordGps(
        tripId: _tripId,
        latitude: position.latitude,
        longitude: position.longitude,
        speedKmh: position.speed.isFinite && position.speed >= 0
            ? position.speed * 3.6
            : null,
      );
      final reached = await _api.checkDestination(
        tripId: _tripId,
        latitude: position.latitude,
        longitude: position.longitude,
      );
      if (mounted) setState(() => _destinationReached = reached);
    } catch (error) {
      if (mounted) setState(() => _trackingError = error.toString());
    } finally {
      _processingLocation = false;
    }
  }

  Future<void> _endTrip() async {
    if (_endingTrip) return;
    final position = _currentPosition;
    if (position == null) {
      _showMessage('Waiting for the phone GPS location.');
      return;
    }
    setState(() => _endingTrip = true);
    try {
      await _api.endTrip(
        tripId: _tripId,
        latitude: position.latitude,
        longitude: position.longitude,
      );
      if (!mounted) return;
      setState(() {
        _tripEnded = true;
        _trackingError = null;
      });
      await _positionSubscription?.cancel();
      _showMessage('Trip ended. Capture the end dashboard photo to finish.');
    } catch (error) {
      if (mounted) _showMessage('Could not end the trip: $error');
    } finally {
      if (mounted) setState(() => _endingTrip = false);
    }
  }

  Future<void> _takeEndDashboardPhoto() async {
    final imagePath = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => CameraScreen(
          camera: widget.camera,
          title: 'End dashboard',
          instruction: 'Frame the dashboard with the end odometer and fuel gauge clearly visible.',
        ),
      ),
    );
    if (imagePath != null && mounted) {
      setState(() => _endDashboardImagePath = imagePath);
    }
  }

  Future<void> _uploadEndEvidence() async {
    if (_endDashboardImagePath == null) {
      _showMessage('Capture the end dashboard photo first.');
      return;
    }
    var position = _currentPosition;
    if (position == null) {
      try {
        position = await Geolocator.getCurrentPosition(
          locationSettings: const LocationSettings(
            accuracy: LocationAccuracy.high,
            timeLimit: Duration(seconds: 20),
          ),
        );
        if (mounted) setState(() => _currentPosition = position);
      } catch (_) {
        _showMessage('A current GPS position is required for the evidence.');
        return;
      }
    }
    setState(() => _uploadingEndEvidence = true);
    try {
      if (!_endEvidenceUploaded) {
        await _api.uploadEndDashboard(
          tripId: _tripId,
          imagePath: _endDashboardImagePath!,
          latitude: position.latitude,
          longitude: position.longitude,
        );
        if (mounted) setState(() => _endEvidenceUploaded = true);
      }
      await _api.completeTrip(_tripId);
      if (!mounted) return;
      await showDialog<void>(
        context: context,
        builder: (dialogContext) => AlertDialog(
          icon: const Icon(Icons.check_circle, color: Colors.green, size: 40),
          title: const Text('Trip completed'),
          content: const Text('Evidence taken successfully. Trip ended.'),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(dialogContext),
              child: const Text('Done'),
            ),
          ],
        ),
      );
      if (mounted) await _returnToDriverHome();
    } catch (error) {
      if (mounted) _showMessage('Could not finish the trip: $error');
    } finally {
      if (mounted) setState(() => _uploadingEndEvidence = false);
    }
  }

  Future<void> _returnToDriverHome() async {
    final session = await _api.restoreSession();
    if (!mounted) return;
    final role = session?['role']?.toString().toUpperCase();
    final driverId = session?['driverId'];
    if (role == 'DRIVER' && driverId is num) {
      Navigator.of(context).pushAndRemoveUntil(
        MaterialPageRoute<void>(
          builder: (_) => DriverHomeScreen(
            camera: widget.camera,
            driverId: driverId.toInt(),
            driverCode: session?['driverCode']?.toString() ?? '',
            driverName: session?['fullName']?.toString() ?? '',
            username: session?['username']?.toString() ?? '',
          ),
        ),
        (_) => false,
      );
    } else {
      await _api.logout();
      if (!mounted) return;
      Navigator.of(context).pushAndRemoveUntil(
        MaterialPageRoute<void>(
          builder: (_) => LoginScreen(camera: widget.camera),
        ),
        (_) => false,
      );
    }
  }

  List<LatLng> _decodePolyline(String? encoded) {
    if (encoded == null || encoded.isEmpty) return const [];
    final points = <LatLng>[];
    var index = 0;
    var latitude = 0;
    var longitude = 0;
    while (index < encoded.length) {
      var result = 0;
      var shift = 0;
      int value;
      do {
        value = encoded.codeUnitAt(index++) - 63;
        result |= (value & 0x1f) << shift;
        shift += 5;
      } while (value >= 0x20 && index < encoded.length);
      latitude += (result & 1) != 0 ? ~(result >> 1) : result >> 1;
      result = 0;
      shift = 0;
      do {
        value = encoded.codeUnitAt(index++) - 63;
        result |= (value & 0x1f) << shift;
        shift += 5;
      } while (value >= 0x20 && index < encoded.length);
      longitude += (result & 1) != 0 ? ~(result >> 1) : result >> 1;
      points.add(LatLng(latitude / 1e5, longitude / 1e5));
    }
    return points;
  }

  void _showMessage(String message) =>
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(message)));

  @override
  Widget build(BuildContext context) {
    final routePoints = _routePoints;
    final midpoint = LatLng(
      (_origin.latitude + _destination.latitude) / 2,
      (_origin.longitude + _destination.longitude) / 2,
    );
    final destinationDistance = _currentPosition == null
        ? null
        : Geolocator.distanceBetween(
            _currentPosition!.latitude,
            _currentPosition!.longitude,
            _destination.latitude,
            _destination.longitude,
          );
    final canEnd = _destinationReached;
    final routeKm = widget.trip['routeDistanceMeters'] is num
        ? (widget.trip['routeDistanceMeters'] as num).toDouble() / 1000
        : widget.trip['plannedDistanceKm'];
    final routeMinutes = widget.trip['routeDurationSeconds'] is num
        ? ((widget.trip['routeDurationSeconds'] as num).toDouble() / 60).round()
        : null;

    return PopScope<void>(
      canPop: _tripEnded,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop && !_tripEnded) {
          _showMessage('This trip is active. End it when you arrive.');
        }
      },
      child: Scaffold(
        appBar: AppBar(
          automaticallyImplyLeading: _tripEnded,
          title: Text('Trip #$_tripId'),
        ),
        body: SafeArea(
          child: Column(
            children: [
              Expanded(
                flex: 5,
                child: ClipRRect(
                  borderRadius: const BorderRadius.vertical(
                    bottom: Radius.circular(22),
                  ),
                  child: FlutterMap(
                    options: MapOptions(
                      initialCenter: midpoint,
                      initialZoom: routeKm is num && routeKm > 200
                          ? 6
                          : routeKm is num && routeKm > 60
                          ? 8
                          : 11,
                    ),
                    children: [
                      TileLayer(
                        urlTemplate:
                            'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                        userAgentPackageName: 'com.example.truck_dashboard',
                      ),
                      if (routePoints.isNotEmpty)
                        PolylineLayer(
                          polylines: [
                            Polyline(
                              points: routePoints,
                              strokeWidth: 5,
                              color: Theme.of(context).colorScheme.primary,
                            ),
                          ],
                        ),
                      MarkerLayer(
                        markers: [
                          Marker(
                            point: _origin,
                            width: 44,
                            height: 44,
                            child: const Icon(
                              Icons.trip_origin,
                              color: Colors.green,
                              size: 35,
                            ),
                          ),
                          Marker(
                            point: _destination,
                            width: 44,
                            height: 44,
                            child: const Icon(
                              Icons.flag_rounded,
                              color: Colors.red,
                              size: 35,
                            ),
                          ),
                          if (_currentPosition case final current?)
                            Marker(
                              point: LatLng(
                                current.latitude,
                                current.longitude,
                              ),
                              width: 48,
                              height: 48,
                              child: const Icon(
                                Icons.local_shipping_rounded,
                                color: Color(0xFF087F8C),
                                size: 40,
                              ),
                            ),
                        ],
                      ),
                      const RichAttributionWidget(
                        attributions: [
                          TextSourceAttribution('© OpenStreetMap contributors'),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
              Expanded(
                flex: 6,
                child: SingleChildScrollView(
                  padding: const EdgeInsets.fromLTRB(16, 13, 16, 18),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Card(
                        child: Padding(
                          padding: const EdgeInsets.all(16),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                children: [
                                  Expanded(
                                    child: Text(
                                      'Trip overview',
                                      style: Theme.of(context)
                                          .textTheme
                                          .titleLarge
                                          ?.copyWith(
                                            fontWeight: FontWeight.w800,
                                          ),
                                    ),
                                  ),
                                  _statusChip(context),
                                ],
                              ),
                              const SizedBox(height: 12),
                              _routeRow(
                                Icons.trip_origin,
                                widget.trip['origin']?.toString() ?? 'Pickup',
                                Colors.green,
                              ),
                              Padding(
                                padding: const EdgeInsets.only(left: 10),
                                child: Container(
                                  width: 2,
                                  height: 13,
                                  color: Theme.of(context)
                                      .colorScheme
                                      .outlineVariant,
                                ),
                              ),
                              _routeRow(
                                Icons.flag_rounded,
                                widget.trip['destination']?.toString() ??
                                    'Destination',
                                Colors.red,
                              ),
                              const SizedBox(height: 14),
                              Row(
                                children: [
                                  Expanded(
                                    child: _metric(
                                      context,
                                      'PLANNED DISTANCE',
                                      routeKm is num
                                          ? '${routeKm.toStringAsFixed(1)} km'
                                          : '—',
                                    ),
                                  ),
                                  Expanded(
                                    child: _metric(
                                      context,
                                      'EST. DURATION',
                                      routeMinutes is int
                                          ? '$routeMinutes min'
                                          : '—',
                                    ),
                                  ),
                                  Expanded(
                                    child: _metric(
                                      context,
                                      'GPS',
                                      _currentPosition == null
                                          ? 'Waiting'
                                          : 'Active',
                                    ),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ),
                      if (_trackingError != null) ...[
                        Card(
                          color: Theme.of(context).colorScheme.errorContainer,
                          child: Padding(
                            padding: const EdgeInsets.all(12),
                            child: Row(
                              children: [
                                Icon(
                                  Icons.warning_amber_rounded,
                                  color: Theme.of(context).colorScheme.error,
                                ),
                                const SizedBox(width: 8),
                                Expanded(child: Text(_trackingError!)),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(height: 8),
                      ],
                      if (_tripEnded) ...[
                        Card(
                          child: Padding(
                            padding: const EdgeInsets.all(14),
                            child: Row(
                              children: [
                                const Icon(
                                  Icons.fact_check_outlined,
                                  color: Color(0xFF087F8C),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Text(
                                    'Trip ended. Capture and upload the end dashboard evidence to complete the trip.',
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(height: 8),
                        OutlinedButton.icon(
                          onPressed: _uploadingEndEvidence
                              ? null
                              : _takeEndDashboardPhoto,
                          icon: const Icon(Icons.camera_alt_outlined),
                          label: Text(
                            _endDashboardImagePath == null
                                ? 'Capture end dashboard'
                                : 'Retake end dashboard photo',
                          ),
                        ),
                        if (_endDashboardImagePath != null && !_endEvidenceUploaded) ...[
                          const SizedBox(height: 8),
                          ClipRRect(
                            borderRadius: BorderRadius.circular(14),
                            child: Image.file(
                              File(_endDashboardImagePath!),
                              height: 130,
                              fit: BoxFit.cover,
                            ),
                          ),
                        ],
                        const SizedBox(height: 8),
                        SizedBox(
                          height: 52,
                          child: FilledButton.icon(
                            onPressed: _uploadingEndEvidence
                                ? null
                                : _uploadEndEvidence,
                            icon: _uploadingEndEvidence
                                ? const SizedBox(
                                    width: 20,
                                    height: 20,
                                    child: CircularProgressIndicator(
                                      strokeWidth: 2,
                                      color: Colors.white,
                                    ),
                                  )
                                : const Icon(Icons.cloud_upload_outlined),
                            label: Text(
                              _uploadingEndEvidence
                                  ? 'Uploading and completing…'
                                  : _endEvidenceUploaded
                                  ? 'Retry trip completion'
                                  : 'Upload evidence and complete',
                            ),
                          ),
                        ),
                      ] else ...[
                        Card(
                          child: Padding(
                            padding: const EdgeInsets.all(13),
                            child: Row(
                              children: [
                                Icon(
                                  _destinationReached
                                      ? Icons.check_circle
                                      : Icons.near_me_outlined,
                                  color: _destinationReached
                                      ? Colors.green
                                      : Theme.of(context).colorScheme.primary,
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text(
                                        _destinationReached
                                            ? 'Destination reached'
                                            : 'Destination not reached yet',
                                        style: const TextStyle(
                                          fontWeight: FontWeight.w800,
                                        ),
                                      ),
                                      Text(
                                        _destinationReached
                                            ? 'Within the required 200 m radius. You can end the trip.'
                                            : destinationDistance == null
                                            ? 'Waiting for a location update.'
                                            : 'About ${(destinationDistance / 1000).toStringAsFixed(destinationDistance < 1000 ? 2 : 1)} km away. Reach within 200 m to end.',
                                      ),
                                    ],
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(height: 8),
                        SizedBox(
                          height: 52,
                          child: FilledButton.icon(
                            onPressed: canEnd && !_endingTrip ? _endTrip : null,
                            icon: _endingTrip
                                ? const SizedBox(
                                    width: 20,
                                    height: 20,
                                    child: CircularProgressIndicator(
                                      strokeWidth: 2,
                                      color: Colors.white,
                                    ),
                                  )
                                : const Icon(Icons.flag_outlined),
                            label: Text(
                              _endingTrip ? 'Ending trip…' : 'End trip',
                            ),
                          ),
                        ),
                        if (!_destinationReached)
                          Padding(
                            padding: const EdgeInsets.only(top: 7),
                            child: Text(
                              'Reach the exact selected destination to enable End Trip.',
                              textAlign: TextAlign.center,
                              style: Theme.of(context).textTheme.bodySmall,
                            ),
                          ),
                      ],
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _routeRow(IconData icon, String text, Color color) => Row(
    children: [
      Icon(icon, color: color, size: 19),
      const SizedBox(width: 9),
      Expanded(
        child: Text(
          text,
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
          style: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
    ],
  );

  Widget _metric(BuildContext context, String title, String value) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(
        title,
        style: Theme.of(context).textTheme.labelSmall
            ?.copyWith(letterSpacing: .4),
      ),
      const SizedBox(height: 3),
      Text(value, style: const TextStyle(fontWeight: FontWeight.w800)),
    ],
  );

  Widget _statusChip(BuildContext context) {
    final active = !_tripEnded;
    return Chip(
      avatar: Icon(
        active ? Icons.circle : Icons.check_circle,
        size: 14,
        color: active ? Colors.green : Theme.of(context).colorScheme.primary,
      ),
      label: Text(
        active ? 'ONGOING' : 'NEEDS EVIDENCE',
        style: const TextStyle(fontSize: 10, fontWeight: FontWeight.w800),
      ),
      visualDensity: VisualDensity.compact,
      side: BorderSide.none,
    );
  }
}
