import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

import '../services/api_service.dart';
import '../services/trip_recovery.dart';
import 'login_screen.dart';
import 'start_trip_evidence_screen.dart';
import 'trip_tracking_screen.dart';
import 'vehicle_selection_screen.dart';

class DriverHomeScreen extends StatefulWidget {
  final CameraDescription camera;
  final int driverId;
  final String driverCode;
  final String driverName;
  final String username;

  const DriverHomeScreen({
    super.key,
    required this.camera,
    required this.driverId,
    required this.driverCode,
    required this.driverName,
    required this.username,
  });

  @override
  State<DriverHomeScreen> createState() => _DriverHomeScreenState();
}

class _DriverHomeScreenState extends State<DriverHomeScreen> {
  final FleetApiService _api = FleetApiService();
  bool _loading = true;
  String? _error;
  Map<String, dynamic>? _unfinishedTrip;

  @override
  void initState() {
    super.initState();
    _loadUnfinishedTrip();
  }

  @override
  void dispose() {
    _api.close();
    super.dispose();
  }

  Future<void> _loadUnfinishedTrip() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final trips = await _api.getDriverTrips(widget.driverId);
      final unfinished = mostRecentUnfinishedTrip(trips);
      if (mounted) setState(() => _unfinishedTrip = unfinished);
    } catch (error) {
      if (mounted) setState(() => _error = error.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openTrip(Map<String, dynamic> trip) async {
    if (trip['status']?.toString().toUpperCase() == 'AWAITING_START_EVIDENCE') {
      final assignment = trip['assignment'];
      final vehicle = trip['vehicle'];
      await Navigator.push(
        context,
        MaterialPageRoute(
          builder: (_) => StartTripEvidenceScreen(
            existingTrip: trip,
            assignmentId: assignment is Map && assignment['assignmentId'] is num
                ? (assignment['assignmentId'] as num).toInt()
                : 0,
            vehicleNumber: vehicle is Map
                ? vehicle['registrationNumber']?.toString() ?? vehicle['vehicleCode']?.toString() ?? 'Assigned vehicle'
                : 'Assigned vehicle',
            camera: widget.camera,
          ),
        ),
      );
      _loadUnfinishedTrip();
      return;
    }
    await Navigator.push(
      context,
      MaterialPageRoute(
        builder: (_) => TripTrackingScreen(trip: trip, camera: widget.camera),
      ),
    );
    _loadUnfinishedTrip();
  }

  Future<void> _startTrip() async {
    await Navigator.push(
      context,
      MaterialPageRoute(
        builder: (_) => VehicleSelectionScreen(
          camera: widget.camera,
          driverId: widget.driverId,
        ),
      ),
    );
    _loadUnfinishedTrip();
  }

  Future<void> _logout() async {
    await _api.logout();
    if (!mounted) return;
    Navigator.of(context).pushAndRemoveUntil(
      MaterialPageRoute<void>(
        builder: (_) => LoginScreen(camera: widget.camera),
      ),
      (_) => false,
    );
  }

  @override
  Widget build(BuildContext context) {
    final trip = _unfinishedTrip;
    final tripStatus = trip?['status']?.toString().toUpperCase();
    final firstName = widget.driverName.trim().isEmpty
        ? widget.username
        : widget.driverName.trim().split(' ').first;
    final colors = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Driver dashboard'),
        actions: [
          IconButton(
            tooltip: 'Refresh trip status',
            onPressed: _loading ? null : _loadUnfinishedTrip,
            icon: const Icon(Icons.refresh),
          ),
          IconButton(
            tooltip: 'Log out',
            onPressed: _logout,
            icon: const Icon(Icons.logout),
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: _loadUnfinishedTrip,
        child: ListView(
          padding: const EdgeInsets.fromLTRB(18, 8, 18, 28),
          children: [
            Container(
              padding: const EdgeInsets.all(22),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(24),
                gradient: const LinearGradient(
                  colors: [Color(0xFF102C46), Color(0xFF087F8C)],
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                ),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'YOUR SHIFT',
                    style: TextStyle(
                      color: Colors.white70,
                      letterSpacing: 1.3,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    'Good day, $firstName',
                    style: const TextStyle(
                      color: Colors.white,
                      fontSize: 25,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                  const SizedBox(height: 14),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      _headerChip(
                        Icons.badge_outlined,
                        widget.driverCode.isEmpty
                            ? 'Driver #${widget.driverId}'
                            : widget.driverCode,
                      ),
                      _headerChip(
                        Icons.verified_user_outlined,
                        'Driver account',
                      ),
                    ],
                  ),
                ],
              ),
            ),
            const SizedBox(height: 18),
            Row(
              children: [
                Expanded(
                  child: _quickCard(
                    context,
                    icon: Icons.route_outlined,
                    title: 'Trip control',
                    detail: trip == null
                        ? 'Ready for a new trip'
                        : 'Trip #${trip['tripId']} active',
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: _quickCard(
                    context,
                    icon: Icons.fact_check_outlined,
                    title: 'Evidence',
                    detail: tripStatus == 'AWAITING_END_EVIDENCE'
                        ? 'End photo needed'
                        : 'Dashboard photos',
                  ),
                ),
              ],
            ),
            const SizedBox(height: 22),
            Row(
              children: [
                Expanded(
                  child: Text(
                    'Current activity',
                    style: Theme.of(context).textTheme.titleLarge
                        ?.copyWith(fontWeight: FontWeight.w800),
                  ),
                ),
                if (_loading)
                  const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  ),
              ],
            ),
            const SizedBox(height: 10),
            if (_error != null)
              Card(
                child: ListTile(
                  leading: Icon(Icons.wifi_off, color: colors.error),
                  title: const Text('Could not refresh trip status'),
                  subtitle: Text(_error!),
                  trailing: IconButton(
                    onPressed: _loadUnfinishedTrip,
                    icon: const Icon(Icons.refresh),
                  ),
                ),
              ),
            if (!_loading && _error == null && trip != null)
              Card(
                clipBehavior: Clip.antiAlias,
                child: InkWell(
                  onTap: () => _openTrip(trip),
                  child: Padding(
                    padding: const EdgeInsets.all(18),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            CircleAvatar(
                              backgroundColor: colors.primaryContainer,
                              child: Icon(
                                    tripStatus == 'ONGOING'
                                        ? Icons.local_shipping_outlined
                                        : Icons.camera_alt_outlined,
                                color: colors.primary,
                              ),
                            ),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    tripStatus == 'ONGOING'
                                        ? 'Trip in progress'
                                        : tripStatus == 'AWAITING_START_EVIDENCE'
                                        ? 'Start dashboard evidence needed'
                                        : 'End dashboard evidence needed',
                                    style: const TextStyle(
                                      fontWeight: FontWeight.w800,
                                    ),
                                  ),
                                  Text(
                                    'Trip #${trip['tripId']} · ${tripStatus ?? 'ACTIVE'}',
                                    style: Theme.of(context)
                                        .textTheme
                                        .bodySmall,
                                  ),
                                ],
                              ),
                            ),
                            const Icon(Icons.arrow_forward_ios, size: 17),
                          ],
                        ),
                        const SizedBox(height: 14),
                        _routeLine(
                          Icons.trip_origin,
                          trip['origin']?.toString() ?? 'Pickup',
                          colors.primary,
                        ),
                        Padding(
                          padding: const EdgeInsets.only(left: 11),
                          child: Container(
                            width: 2,
                            height: 15,
                            color: colors.outlineVariant,
                          ),
                        ),
                        _routeLine(
                          Icons.flag_outlined,
                          trip['destination']?.toString() ?? 'Destination',
                          colors.tertiary,
                        ),
                        const SizedBox(height: 12),
                        Text(
                          'Tap to resume this trip',
                          style: TextStyle(
                            color: colors.primary,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            if (!_loading && _error == null && trip == null)
              Card(
                child: const Padding(
                  padding: EdgeInsets.all(18),
                  child: Row(
                    children: [
                      Icon(Icons.check_circle_outline, color: Colors.green),
                      SizedBox(width: 12),
                      Expanded(
                        child: Text(
                          'No trips. Select your assigned vehicle to begin.',
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            const SizedBox(height: 20),
            SizedBox(
              height: 54,
              child: FilledButton.icon(
                onPressed: _loading || _error != null || trip != null
                    ? null
                    : _startTrip,
                icon: const Icon(Icons.qr_code_scanner),
                label: const Text('Start a trip'),
              ),
            ),
            if (trip != null)
              const Padding(
                padding: EdgeInsets.only(top: 10),
                child: Text(
                  'Complete the current trip before starting another.',
                  textAlign: TextAlign.center,
                ),
              ),
          ],
        ),
      ),
    );
  }

  Widget _headerChip(IconData icon, String text) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 7),
    decoration: BoxDecoration(
      color: Colors.white.withValues(alpha: .14),
      borderRadius: BorderRadius.circular(20),
    ),
    child: Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon, color: Colors.white, size: 16),
        const SizedBox(width: 6),
        Text(
          text,
          style: const TextStyle(
            color: Colors.white,
            fontWeight: FontWeight.w600,
          ),
        ),
      ],
    ),
  );

  Widget _quickCard(
    BuildContext context, {
    required IconData icon,
    required String title,
    required String detail,
  }) => Card(
    child: Padding(
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, color: Theme.of(context).colorScheme.primary),
          const SizedBox(height: 12),
          Text(title, style: const TextStyle(fontWeight: FontWeight.w800)),
          const SizedBox(height: 3),
          Text(detail, style: Theme.of(context).textTheme.bodySmall),
        ],
      ),
    ),
  );

  Widget _routeLine(IconData icon, String label, Color color) => Row(
    children: [
      Icon(icon, size: 18, color: color),
      const SizedBox(width: 9),
      Expanded(
        child: Text(label, maxLines: 2, overflow: TextOverflow.ellipsis),
      ),
    ],
  );
}
