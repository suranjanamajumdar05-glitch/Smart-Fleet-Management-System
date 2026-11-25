import 'dart:async';

import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

import '../login_screen.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';
import 'vehicle_management_screen.dart';
import 'driver_management_screen.dart';
import 'assignment_history_screen.dart';
import 'trip_monitoring_screen.dart';
import 'evidence_fuel_screen.dart';
import 'fuel_anomalies_screen.dart';
import 'alerts_screen.dart';
import 'car_documents_screen.dart';
import '../../services/api_service.dart';
import '../../widgets/fleet_widgets.dart';

class AdminDashboardScreen extends StatefulWidget {
  final CameraDescription camera;

  const AdminDashboardScreen({super.key, required this.camera});

  @override
  State<AdminDashboardScreen> createState() => _AdminDashboardScreenState();
}

class _AdminDashboardScreenState extends State<AdminDashboardScreen> {
  late Future<AdminDashboardMetrics> _dashboard;
  final Set<String> _knownAlertIds = {};
  Timer? _notificationPoller;
  bool _alertsInitialized = false;
  int _notificationCount = 0;

  @override
  void initState() {
    super.initState();
    _loadDashboard();
    _refreshNotifications();
    _notificationPoller = Timer.periodic(
      const Duration(seconds: 15),
      (_) => _refreshNotifications(),
    );
  }

  @override
  void dispose() {
    _notificationPoller?.cancel();
    super.dispose();
  }

  void _loadDashboard() {
    _dashboard = ApiService.getDashboard();
  }

  void _retry() => setState(_loadDashboard);

  Future<void> _logout() async {
    final api = FleetApiService();
    await api.logout();
    api.close();
    if (!mounted) return;
    Navigator.of(context).pushAndRemoveUntil(
      MaterialPageRoute<void>(
        builder: (_) => LoginScreen(camera: widget.camera),
      ),
      (_) => false,
    );
  }

  void _open(BuildContext context, Widget screen) =>
      Navigator.push(context, MaterialPageRoute<void>(builder: (_) => screen));

  Future<void> _refreshNotifications() async {
    try {
      final alerts = await ApiService.getAdminAlerts();
      if (!mounted) return;
      final fresh = _alertsInitialized
          ? alerts.where((alert) => !_knownAlertIds.contains(alert.id)).toList()
          : const <AdminAlertRecord>[];
      _knownAlertIds
        ..clear()
        ..addAll(alerts.map((alert) => alert.id));
      setState(() => _notificationCount = alerts.length);
      _alertsInitialized = true;
      if (fresh.isNotEmpty && ModalRoute.of(context)?.isCurrent == true) {
        ScaffoldMessenger.of(context)
          ..hideCurrentSnackBar()
          ..showSnackBar(
            SnackBar(content: Text('${fresh.first.title}: ${fresh.first.message}')),
          );
      }
    } catch (_) {
      // The dashboard can still be used while the backend is unavailable.
    }
  }

  @override
  Widget build(BuildContext context) {
    final items = <(String, String, IconData, Widget)>[
      (
        'Vehicles',
        'Manage fleet and QR codes',
        Icons.local_shipping_outlined,
        const VehicleManagementScreen(),
      ),
      (
        'Vehicle Documents',
        'View and upload vehicle certificates',
        Icons.description_outlined,
        const CarDocumentsScreen(),
      ),
      (
        'Drivers',
        'View driver accounts',
        Icons.badge_outlined,
        const DriverManagementScreen(),
      ),
      (
        'Assignment history',
        'QR based vehicle history',
        Icons.history,
        const AssignmentHistoryScreen(),
      ),
      (
        'Trips',
        'Active and completed trips',
        Icons.route_outlined,
        const TripMonitoringScreen(),
      ),
      (
        'Trip Evidence',
        'Start/end dashboard photos and readings',
        Icons.fact_check_outlined,
        const EvidenceFuelScreen(),
      ),
      (
        'Fuel Anomalies',
        'Trips flagged by fuel analysis',
        Icons.warning_amber_rounded,
        const FuelAnomaliesScreen(),
      ),
    ];
    return Scaffold(
      backgroundColor: FleetColors.canvas,
      appBar: adminAppBar(
        'Admin Dashboard',
        actions: [
          Badge(
            isLabelVisible: _notificationCount > 0,
            label: Text(_notificationCount > 99 ? '99+' : '$_notificationCount'),
            child: IconButton(
              tooltip: 'Alerts',
              onPressed: () => _open(context, const AlertsScreen()),
              icon: const Icon(Icons.notifications_active_outlined, color: FleetColors.navy),
            ),
          ),
          IconButton(
            tooltip: 'Log out',
            onPressed: _logout,
            icon: const Icon(Icons.logout, color: FleetColors.navy),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.only(bottom: 24),
        children: [
          const Padding(
            padding: EdgeInsets.all(16),
            child: FleetHeroPanel(
              eyebrow: 'Smart Fleet System',
              title: 'Welcome, Admin',
              subtitle: 'Your fleet overview at a glance',
            ),
          ),
          FutureBuilder<AdminDashboardMetrics>(
            future: _dashboard,
            builder: (context, snapshot) {
              final data = snapshot.data;
              return Column(
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: _metric(
                          'Vehicles',
                          data?.totalVehicles.toString() ?? 'â€”',
                          Icons.local_shipping_outlined,
                        ),
                      ),
                      Expanded(
                        child: _metric(
                          'Drivers',
                          data?.totalDrivers.toString() ?? 'â€”',
                          Icons.badge_outlined,
                        ),
                      ),
                      Expanded(
                        child: _metric(
                          'Active / inactive',
                          data == null
                              ? 'â€”'
                              : '${data.activeVehicles} / ${data.inactiveVehicles}',
                          Icons.check_circle_outline,
                        ),
                      ),
                    ],
                  ),
                  if (snapshot.connectionState == ConnectionState.waiting)
                    const Padding(
                      padding: EdgeInsets.symmetric(
                        horizontal: 16,
                        vertical: 8,
                      ),
                      child: LinearProgressIndicator(),
                    ),
                  if (snapshot.hasError)
                    adminCard(
                      child: Row(
                        children: [
                          const Icon(Icons.cloud_off, color: FleetColors.amber),
                          const SizedBox(width: 12),
                          Expanded(child: Text(snapshot.error.toString())),
                          IconButton(
                            tooltip: 'Retry',
                            onPressed: _retry,
                            icon: const Icon(Icons.refresh),
                          ),
                        ],
                      ),
                    ),
                ],
              );
            },
          ),
          adminSection('Fleet workspace'),
          ...items.map(
            (item) => adminCard(
              child: ListTile(
                contentPadding: EdgeInsets.zero,
                leading: CircleAvatar(
                  backgroundColor: const Color(0xFFEAF2FA),
                  child: Icon(item.$3, color: FleetColors.blue),
                ),
                title: Text(
                  item.$1,
                  style: const TextStyle(fontWeight: FontWeight.w700),
                ),
                subtitle: Text(item.$2),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => _open(context, item.$4),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _metric(String title, String value, IconData icon) =>
      FleetMetricTile(icon: icon, label: title, value: value);
}
