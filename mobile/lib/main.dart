import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

import 'screens/company_screen.dart';
import 'screens/driver_screen.dart';
import 'screens/login_screen.dart';
import 'screens/start_trip_evidence_screen.dart';
import 'screens/trip_tracking_screen.dart';
import 'services/api_service.dart';
import 'services/trip_recovery.dart';
import 'theme/fleet_theme.dart';

bool _startupResolved = false;

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final cameras = await availableCameras();
  final firstCamera = cameras.first;

  runApp(SmartFleetApp(camera: firstCamera));
}

class SmartFleetApp extends StatelessWidget {
  final CameraDescription camera;
  static final GlobalKey<NavigatorState> _navigatorKey =
      GlobalKey<NavigatorState>();

  const SmartFleetApp({super.key, required this.camera});

  @override
  Widget build(BuildContext context) {
    FleetApiService.onUnauthorized = () {
      if (!_startupResolved) return;
      final navigator = _navigatorKey.currentState;
      if (navigator == null) return;
      navigator.pushAndRemoveUntil(
        MaterialPageRoute<void>(builder: (_) => LoginScreen(camera: camera)),
        (_) => false,
      );
    };

    return MaterialApp(
      navigatorKey: _navigatorKey,
      debugShowCheckedModeBanner: false,
      theme: FleetTheme.data,
      title: 'Smart Fleet System',
      home: _SessionRestoreScreen(camera: camera),
    );
  }
}

class _SessionRestoreScreen extends StatefulWidget {
  final CameraDescription camera;

  const _SessionRestoreScreen({required this.camera});

  @override
  State<_SessionRestoreScreen> createState() => _SessionRestoreScreenState();
}

class _SessionRestoreScreenState extends State<_SessionRestoreScreen> {
  late Future<Widget> _destination;

  @override
  void initState() {
    super.initState();
    _loadDestination();
  }

  void _loadDestination() {
    _destination = _restoreDestination();
    _destination.then<void>(
      (_) => _startupResolved = true,
      onError: (_) => _startupResolved = true,
    );
  }

  Future<Widget> _restoreDestination() async {
    final api = FleetApiService();
    try {
      final session = await api.restoreSession();
      if (session == null) return LoginScreen(camera: widget.camera);

      final role = session['role']?.toString().toUpperCase() ?? '';
      if (role == 'DRIVER') {
        final driverId = session['driverId'];
        if (driverId is! num) {
          await api.logout();
          return LoginScreen(camera: widget.camera);
        }

        final trips = await api.getDriverTrips(driverId.toInt());
        final trip = mostRecentUnfinishedTrip(trips);

        if (trip != null) {
          if (trip['status']?.toString().toUpperCase() ==
              'AWAITING_START_EVIDENCE') {
            final assignment = trip['assignment'];
            final vehicle = trip['vehicle'];
            return StartTripEvidenceScreen(
              existingTrip: trip,
              assignmentId:
                  assignment is Map && assignment['assignmentId'] is num
                  ? (assignment['assignmentId'] as num).toInt()
                  : 0,
              vehicleNumber: vehicle is Map
                  ? vehicle['registrationNumber']?.toString() ??
                        vehicle['vehicleCode']?.toString() ??
                        'Assigned vehicle'
                  : 'Assigned vehicle',
              camera: widget.camera,
            );
          }
          return TripTrackingScreen(trip: trip, camera: widget.camera);
        }
        return _driverHome(session, driverId.toInt());
      }

      if (role == 'ADMIN' || role == 'MANAGER') {
        // Validate the saved token against an existing protected endpoint.
        await api.getVehicles();
        return CompanyDashboardScreen(camera: widget.camera);
      }

      await api.logout();
      return LoginScreen(camera: widget.camera);
    } on FleetApiException {
      if (!await api.hasSavedSession()) {
        return LoginScreen(camera: widget.camera);
      }
      rethrow;
    } finally {
      api.close();
    }
  }

  Widget _driverHome(Map<String, dynamic> session, int driverId) {
    return DriverHomeScreen(
      camera: widget.camera,
      driverId: driverId,
      driverCode: session['driverCode']?.toString() ?? '',
      driverName: session['fullName']?.toString() ?? '',
      username: session['username']?.toString() ?? '',
    );
  }

  Future<void> _retry() async {
    setState(_loadDestination);
  }

  Future<void> _returnToLogin() async {
    await FleetApiService().logout();
    if (!mounted) return;
    setState(() {
      _destination = Future.value(LoginScreen(camera: widget.camera));
      _startupResolved = true;
    });
  }

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<Widget>(
      future: _destination,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Scaffold(
            body: Center(child: CircularProgressIndicator()),
          );
        }
        if (snapshot.hasError) {
          return Scaffold(
            body: Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const Text(
                      'Could not connect to SmartFleet to restore your session.',
                      textAlign: TextAlign.center,
                    ),
                    const SizedBox(height: 16),
                    ElevatedButton(
                      onPressed: _retry,
                      child: const Text('Retry connection'),
                    ),
                    TextButton(
                      onPressed: _returnToLogin,
                      child: const Text('Return to login'),
                    ),
                  ],
                ),
              ),
            ),
          );
        }
        return snapshot.data ?? LoginScreen(camera: widget.camera);
      },
    );
  }
}
