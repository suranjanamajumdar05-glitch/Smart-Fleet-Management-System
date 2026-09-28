import 'dart:async';

import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';

class AlertsScreen extends StatefulWidget {
  const AlertsScreen({super.key});

  @override
  State<AlertsScreen> createState() => _AlertsScreenState();
}

class _AlertsScreenState extends State<AlertsScreen> {
  late Future<List<AdminAlertRecord>> _alerts;
  Timer? _poller;

  @override
  void initState() {
    super.initState();
    _load();
    _poller = Timer.periodic(const Duration(seconds: 15), (_) {
      if (mounted) setState(_load);
    });
  }

  void _load() => _alerts = ApiService.getAdminAlerts();

  Future<void> _refresh() async {
    setState(_load);
    await _alerts;
  }

  @override
  void dispose() {
    _poller?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Alerts'),
    body: FutureBuilder<List<AdminAlertRecord>>(
      future: _alerts,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text('Could not load alerts: ${snapshot.error}'),
                TextButton.icon(
                  onPressed: () => setState(_load),
                  icon: const Icon(Icons.refresh),
                  label: const Text('Retry'),
                ),
              ],
            ),
          );
        }
        final records = snapshot.data ?? const <AdminAlertRecord>[];
        return RefreshIndicator(
          onRefresh: _refresh,
          child: records.isEmpty
              ? ListView(children: [adminEmpty('No completed-trip notifications yet.')])
              : ListView(
                  padding: const EdgeInsets.only(bottom: 16),
                  children: [
                    adminSection('In-app notifications · refreshes every 15 seconds'),
                    ...records.map(_alertCard),
                  ],
                ),
        );
      },
    ),
  );

  Widget _alertCard(AdminAlertRecord alert) {
    final anomaly = alert.type == 'FUEL_ANOMALY';
    return adminCard(
      child: ListTile(
        contentPadding: EdgeInsets.zero,
        leading: CircleAvatar(
          backgroundColor: anomaly ? const Color(0xFFFCE9E6) : const Color(0xFFE6F5EC),
          child: Icon(
            anomaly ? Icons.warning_amber_rounded : Icons.check_circle_outline,
            color: anomaly ? FleetColors.red : FleetColors.green,
          ),
        ),
        title: Text(alert.title, style: const TextStyle(fontWeight: FontWeight.w800)),
        subtitle: Padding(
          padding: const EdgeInsets.only(top: 6),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(alert.message),
              const SizedBox(height: 4),
              Text(
                '${alert.driverName} · ${alert.registrationNumber} (${alert.vehicleCode}) · ${_date(alert.occurredAt)}',
                style: const TextStyle(color: FleetColors.muted),
              ),
            ],
          ),
        ),
      ),
    );
  }

  String _date(String? value) {
    final parsed = value == null ? null : DateTime.tryParse(value)?.toLocal();
    if (parsed == null) return 'Time unavailable';
    return '${parsed.day.toString().padLeft(2, '0')}/${parsed.month.toString().padLeft(2, '0')}/${parsed.year} '
        '${parsed.hour.toString().padLeft(2, '0')}:${parsed.minute.toString().padLeft(2, '0')}';
  }
}
