import 'dart:io';

import 'package:camera/camera.dart';
import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';

import '../models/geocoding_result.dart';
import '../services/api_service.dart';
import '../widgets/location_search_field.dart';
import 'camera_screen.dart';
import 'trip_tracking_screen.dart';

class StartTripEvidenceScreen extends StatefulWidget {
  final String vehicleNumber;
  final CameraDescription camera;
  final int assignmentId;
  final Map<String, dynamic>? existingTrip;

  const StartTripEvidenceScreen({
    super.key,
    required this.vehicleNumber,
    required this.camera,
    required this.assignmentId,
    this.existingTrip,
  });

  @override
  State<StartTripEvidenceScreen> createState() =>
      _StartTripEvidenceScreenState();
}

class _StartTripEvidenceScreenState extends State<StartTripEvidenceScreen> {
  final FleetApiService _api = FleetApiService();
  GeocodingResult? _origin;
  GeocodingResult? _destination;
  String? _dashboardImagePath;
  int? _createdTripId;
  Map<String, dynamic>? _createdTrip;
  bool _isSubmitting = false;

  @override
  void initState() {
    super.initState();
    final trip = widget.existingTrip;
    final tripId = trip?['tripId'];
    if (tripId is num) {
      _createdTripId = tripId.toInt();
      _createdTrip = trip;
    }
  }

  @override
  void dispose() {
    _api.close();
    super.dispose();
  }

  Future<Position> _getCurrentPosition() async {
    if (!await Geolocator.isLocationServiceEnabled()) {
      throw const FleetApiException(
        'Turn on Location on your phone to start a trip.',
      );
    }
    var permission = await Geolocator.checkPermission();
    if (permission == LocationPermission.denied) {
      permission = await Geolocator.requestPermission();
    }
    if (permission == LocationPermission.denied) {
      throw const FleetApiException('Location permission was denied.');
    }
    if (permission == LocationPermission.deniedForever) {
      throw const FleetApiException(
        'Enable location permission in your phone app settings.',
      );
    }
    return Geolocator.getCurrentPosition(
      locationSettings: const LocationSettings(
        accuracy: LocationAccuracy.high,
        timeLimit: Duration(seconds: 30),
      ),
    );
  }

  Future<void> takeDashboardPhoto() async {
    final imagePath = await Navigator.push<String>(
      context,
      MaterialPageRoute(
        builder: (_) => CameraScreen(
          camera: widget.camera,
          title: 'Start dashboard',
          instruction: 'Frame the dashboard with the odometer and fuel gauge clearly visible.',
        ),
      ),
    );
    if (imagePath != null && mounted) {
      setState(() => _dashboardImagePath = imagePath);
    }
  }

  Future<void> startTrip() async {
    if (_dashboardImagePath == null) {
      _showMessage('Capture the start dashboard photo first.');
      return;
    }
    final origin = _origin;
    final destination = _destination;
    final routeSource = _createdTrip ?? widget.existingTrip;
    final originName = origin?.displayName ?? routeSource?['origin']?.toString();
    final originLatitude = origin?.latitude ?? _routeCoordinate(routeSource, 'originLatitude');
    final originLongitude = origin?.longitude ?? _routeCoordinate(routeSource, 'originLongitude');
    final destinationName =
        destination?.displayName ?? routeSource?['destination']?.toString();
    final destinationLatitude =
        destination?.latitude ?? _routeCoordinate(routeSource, 'destinationLatitude');
    final destinationLongitude =
        destination?.longitude ?? _routeCoordinate(routeSource, 'destinationLongitude');
    if (originName == null || originLatitude == null || originLongitude == null ||
        destinationName == null || destinationLatitude == null ||
        destinationLongitude == null) {
      _showMessage('Search for and select both the pickup and destination.');
      return;
    }
    setState(() {
      _isSubmitting = true;
      _createdTripId = null;
      _createdTrip = null;
    });
    try {
      final evidencePosition = await _getCurrentPosition();
      final trip = await _api.startTrip(
        assignmentId: widget.assignmentId,
        origin: originName,
        originLatitude: originLatitude,
        originLongitude: originLongitude,
        destination: destinationName,
        destinationLatitude: destinationLatitude,
        destinationLongitude: destinationLongitude,
      );
      final tripId = trip['tripId'];
      if (tripId is! num) {
        throw const FleetApiException(
          'The backend did not return the new trip ID.',
        );
      }
      _createdTripId = tripId.toInt();
      _createdTrip = trip;

      await _api.uploadStartDashboard(
        tripId: _createdTripId!,
        imagePath: _dashboardImagePath!,
        latitude: evidencePosition.latitude,
        longitude: evidencePosition.longitude,
      );
      if (!mounted) return;
      _showMessage('Start evidence accepted. Trip started.');
      final trackingTrip = Map<String, dynamic>.from(_createdTrip!)
        ..['status'] = 'ONGOING';
      Navigator.pushReplacement(
        context,
        MaterialPageRoute(
          builder: (_) =>
              TripTrackingScreen(trip: trackingTrip, camera: widget.camera),
        ),
      );
    } catch (error) {
      if (mounted) {
        final pending = _createdTripId == null
            ? 'No trip was started.'
            : 'Trip #$_createdTripId is still pending; it has not started. Retake the photo or retry after resolving the issue.';
        _showMessage('$pending\n$error');
      }
    } finally {
      if (mounted) setState(() => _isSubmitting = false);
    }
  }

  double? _routeCoordinate(Map<String, dynamic>? trip, String key) {
    final value = trip?[key];
    if (value is num) return value.toDouble();
    return double.tryParse(value?.toString() ?? '');
  }

  void _showMessage(String message) {
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(message)));
  }

  Widget _sectionCard({required Widget child}) => Card(
    margin: EdgeInsets.zero,
    child: Padding(padding: const EdgeInsets.all(18), child: child),
  );

  @override
  Widget build(BuildContext context) {
    final hasCreatedTrip = _createdTripId != null;
    return Scaffold(
      appBar: AppBar(
        title: Text(
          _createdTripId == null
              ? 'Plan your trip'
              : 'Start dashboard evidence',
        ),
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(18, 10, 18, 28),
          children: [
            if (_createdTripId == null)
              _sectionCard(
                child: Row(
                  children: [
                    CircleAvatar(
                      backgroundColor: Theme.of(context)
                          .colorScheme
                          .primaryContainer,
                      child: const Icon(Icons.local_shipping_outlined),
                    ),
                    const SizedBox(width: 14),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          const Text(
                            'Assigned vehicle',
                            style: TextStyle(fontSize: 13),
                          ),
                          Text(
                            widget.vehicleNumber,
                            style: const TextStyle(
                              fontSize: 19,
                              fontWeight: FontWeight.w800,
                            ),
                          ),
                        ],
                      ),
                    ),
                    const Icon(Icons.verified, color: Colors.green),
                  ],
                ),
              )
            else
              _sectionCard(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const Text(
                      'Trip route',
                      style: TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                    const SizedBox(height: 10),
                    Text(_createdTrip?['origin']?.toString() ?? 'Pickup'),
                    const Padding(
                      padding: EdgeInsets.symmetric(vertical: 4),
                      child: Icon(Icons.south, size: 18),
                    ),
                    Text(
                      _createdTrip?['destination']?.toString() ?? 'Destination',
                    ),
                    const SizedBox(height: 6),
                    const Text(
                      'Capture the start dashboard to begin GPS tracking.',
                    ),
                  ],
                ),
              ),
            if (!hasCreatedTrip) ...[
              const SizedBox(height: 14),
              _sectionCard(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const Text(
                      'Route details',
                      style: TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                    const SizedBox(height: 14),
                    LocationSearchField(
                      label: 'Pickup location',
                      hint: 'Address, place, warehouse, postcode…',
                      icon: Icons.trip_origin,
                      onSelected: (place) => setState(() => _origin = place),
                    ),
                    const SizedBox(height: 16),
                    LocationSearchField(
                      label: 'Destination',
                      hint: 'Address, place, warehouse, postcode…',
                      icon: Icons.flag_outlined,
                      onSelected: (place) =>
                          setState(() => _destination = place),
                    ),
                    const SizedBox(height: 10),
                    Text(
                      'Search places, then choose the exact match. © OpenStreetMap contributors',
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                  ],
                ),
              ),
            ],
            const SizedBox(height: 14),
            _sectionCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text(
                    'Start dashboard evidence',
                    style: TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
                  ),
                  const SizedBox(height: 6),
                  const Text(
                    'Include the odometer and fuel gauge in the photo.',
                  ),
                  const SizedBox(height: 12),
                  OutlinedButton.icon(
                    onPressed: _isSubmitting ? null : takeDashboardPhoto,
                    icon: const Icon(Icons.camera_alt_outlined),
                    label: Text(
                      _dashboardImagePath == null
                          ? 'Capture start dashboard'
                          : 'Retake dashboard photo',
                    ),
                  ),
                  if (_dashboardImagePath != null) ...[
                    const SizedBox(height: 12),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(14),
                      child: Image.file(
                        File(_dashboardImagePath!),
                        height: 190,
                        fit: BoxFit.cover,
                      ),
                    ),
                  ],
                  if (hasCreatedTrip) ...[
                    const SizedBox(height: 10),
                    Text(
                      'Trip #$_createdTripId is pending start evidence. It becomes active only after the dashboard readings are accepted. Retry uses this same trip.',
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(height: 18),
            SizedBox(
              height: 54,
              child: FilledButton.icon(
                onPressed: _isSubmitting ? null : startTrip,
                icon: _isSubmitting
                    ? const SizedBox(
                        width: 20,
                        height: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.navigation),
                label: Text(
                  _isSubmitting
                      ? 'Verifying photo and starting…'
                      : hasCreatedTrip
                      ? 'Retry start photo upload'
                      : 'Verify photo and start trip',
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
