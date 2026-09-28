import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';

class FuelAnomaliesScreen extends StatefulWidget {
  const FuelAnomaliesScreen({super.key});

  @override
  State<FuelAnomaliesScreen> createState() => _FuelAnomaliesScreenState();
}

class _FuelAnomaliesScreenState extends State<FuelAnomaliesScreen> {
  late Future<List<FuelAnomalyRecord>> _anomalies;

  @override
  void initState() {
    super.initState();
    _load();
  }

  void _load() => _anomalies = ApiService.getFuelAnomalies();

  Future<void> _refresh() async {
    setState(_load);
    await _anomalies;
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Fuel Anomalies'),
    body: FutureBuilder<List<FuelAnomalyRecord>>(
      future: _anomalies,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text('Could not load fuel anomalies: ${snapshot.error}'),
                TextButton.icon(
                  onPressed: () => setState(_load),
                  icon: const Icon(Icons.refresh),
                  label: const Text('Retry'),
                ),
              ],
            ),
          );
        }
        final records = snapshot.data ?? const <FuelAnomalyRecord>[];
        return RefreshIndicator(
          onRefresh: _refresh,
          child: records.isEmpty
              ? ListView(children: [adminEmpty('No fuel anomalies have been detected.')])
              : ListView(
                  padding: const EdgeInsets.only(bottom: 16),
                  children: [
                    adminSection('Trips flagged by the fuel analysis engine'),
                    ...records.map(_anomalyCard),
                  ],
                ),
        );
      },
    ),
  );

  Widget _anomalyCard(FuelAnomalyRecord anomaly) => adminCard(
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            const Icon(Icons.warning_amber_rounded, color: FleetColors.red),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                'Trip #${anomaly.tripId}',
                style: const TextStyle(fontWeight: FontWeight.w800, fontSize: 17),
              ),
            ),
            adminStatus(anomaly.status, good: false),
          ],
        ),
        const SizedBox(height: 6),
        Text('${anomaly.driverName} · ${anomaly.registrationNumber} (${anomaly.vehicleCode})'),
        const Divider(height: 22),
        adminInfo('Fuel deviation', _percent(anomaly.deviationPercentage), icon: Icons.trending_up),
        adminInfo('Trip distance', _value(anomaly.distanceKm, 'km')),
        adminInfo('Fuel consumed / expected',
            '${_value(anomaly.fuelConsumedLiters, 'L')} / ${_value(anomaly.expectedFuelLiters, 'L')}'),
        adminInfo('Mileage observed / expected',
            '${_value(anomaly.observedMileage, 'km/L')} / ${_value(anomaly.expectedMileage, 'km/L')}'),
        if (anomaly.excessFuelLiters != null)
          adminInfo('Excess fuel', _value(anomaly.excessFuelLiters, 'L')),
      ],
    ),
  );

  String _value(double? value, String unit) =>
      value == null ? 'Not available' : '${value.toStringAsFixed(2)} $unit';

  String _percent(double? value) =>
      value == null ? 'Not available' : '${value.toStringAsFixed(2)}%';
}
