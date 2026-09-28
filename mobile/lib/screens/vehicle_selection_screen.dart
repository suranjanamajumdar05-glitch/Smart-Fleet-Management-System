import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

import '../services/api_service.dart';
import 'qr_scanner_screen.dart';
import 'start_trip_evidence_screen.dart';

class VehicleSelectionScreen extends StatefulWidget {
  final CameraDescription camera;
  final int driverId;

  const VehicleSelectionScreen({
    super.key,
    required this.camera,
    required this.driverId,
  });

  @override
  State<VehicleSelectionScreen> createState() => _VehicleSelectionScreenState();
}

class _VehicleSelectionScreenState extends State<VehicleSelectionScreen> {
  final FleetApiService _api = FleetApiService();
  late Future<List<Map<String, dynamic>>> _vehiclesFuture;
  bool _isProcessingQr = false;

  @override
  void initState() {
    super.initState();
    _vehiclesFuture = _api.getVehicles();
  }

  @override
  void dispose() {
    _api.close();
    super.dispose();
  }

  Future<void> _refreshVehicles() async {
    setState(() => _vehiclesFuture = _api.getVehicles());
    await _vehiclesFuture;
  }

  String _vehicleName(Map<String, dynamic> vehicle) =>
      vehicle['registrationNumber']?.toString() ??
      vehicle['vehicleCode']?.toString() ??
      'Vehicle';

  Future<void> _selectVehicle(Map<String, dynamic> vehicle) async {
    if (_isProcessingQr) return;
    final qrValue = await Navigator.push<String>(
      context,
      MaterialPageRoute(builder: (_) => const QrScannerScreen()),
    );
    if (!mounted || qrValue == null) return;
    setState(() => _isProcessingQr = true);
    try {
      final selectedVehicleId = vehicle['vehicleId'];
      if (selectedVehicleId is! num) {
        throw const FleetApiException(
          'The selected vehicle has no valid backend ID.',
        );
      }
      final assignment = await _api.assignVehicleByQr(
        driverId: widget.driverId,
        vehicleId: selectedVehicleId.toInt(),
        qrIdentifier: qrValue,
      );
      final returnedVehicle = assignment['vehicle'];
      final returnedDriver = assignment['driver'];
      final assignmentId = assignment['assignmentId'];
      final assignedVehicleId = returnedVehicle is Map
          ? returnedVehicle['vehicleId']
          : null;
      final assignedDriverId = returnedDriver is Map
          ? returnedDriver['driverId']
          : null;
      if (assignmentId is! num ||
          assignedVehicleId is! num ||
          assignedVehicleId.toInt() != selectedVehicleId.toInt() ||
          (assignedDriverId is num &&
              assignedDriverId.toInt() != widget.driverId)) {
        throw const FleetApiException(
          'The scanned QR does not match this vehicle and driver.',
        );
      }
      if (!mounted) return;
      await Navigator.push(
        context,
        MaterialPageRoute(
          builder: (_) => StartTripEvidenceScreen(
            vehicleNumber: _vehicleName(vehicle),
            camera: widget.camera,
            assignmentId: assignmentId.toInt(),
          ),
        ),
      );
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Vehicle QR check failed: $error')),
        );
      }
    } finally {
      if (mounted) setState(() => _isProcessingQr = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(title: const Text('Choose vehicle')),
      body: FutureBuilder<List<Map<String, dynamic>>>(
        future: _vehiclesFuture,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    CircleAvatar(
                      radius: 30,
                      backgroundColor: colors.errorContainer,
                      child: Icon(Icons.cloud_off, color: colors.error),
                    ),
                    const SizedBox(height: 14),
                    const Text('Could not load the fleet'),
                    const SizedBox(height: 6),
                    Text(
                      snapshot.error.toString(),
                      textAlign: TextAlign.center,
                    ),
                    const SizedBox(height: 16),
                    FilledButton.icon(
                      onPressed: _refreshVehicles,
                      icon: const Icon(Icons.refresh),
                      label: const Text('Try again'),
                    ),
                  ],
                ),
              ),
            );
          }
          final vehicles = snapshot.data ?? const [];
          if (vehicles.isEmpty) {
            return const Center(
              child: Padding(
                padding: EdgeInsets.all(24),
                child: Text(
                  'There are no active vehicles available right now.',
                ),
              ),
            );
          }
          return Stack(
            children: [
              RefreshIndicator(
                onRefresh: _refreshVehicles,
                child: ListView(
                  padding: const EdgeInsets.fromLTRB(18, 12, 18, 24),
                  children: [
                    Text(
                      'Available fleet',
                      style: Theme.of(context).textTheme.headlineSmall
                          ?.copyWith(fontWeight: FontWeight.w800),
                    ),
                    const SizedBox(height: 5),
                    Text(
                      'Choose the vehicle you are assigned, then scan its QR label.',
                      style: Theme.of(context).textTheme.bodyMedium
                          ?.copyWith(color: colors.onSurfaceVariant),
                    ),
                    const SizedBox(height: 16),
                    for (final vehicle in vehicles) ...[
                      Card(
                        margin: const EdgeInsets.only(bottom: 12),
                        clipBehavior: Clip.antiAlias,
                        child: Padding(
                          padding: const EdgeInsets.all(16),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.stretch,
                            children: [
                              Row(
                                children: [
                                  Container(
                                    width: 56,
                                    height: 56,
                                    decoration: BoxDecoration(
                                      color: colors.primaryContainer,
                                      borderRadius: BorderRadius.circular(16),
                                    ),
                                    child: Icon(
                                      Icons.local_shipping_outlined,
                                      color: colors.primary,
                                      size: 30,
                                    ),
                                  ),
                                  const SizedBox(width: 13),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          _vehicleName(vehicle),
                                          style: const TextStyle(
                                            fontSize: 19,
                                            fontWeight: FontWeight.w800,
                                          ),
                                        ),
                                        const SizedBox(height: 3),
                                        Text(
                                          vehicle['model']?.toString() ??
                                              'Fleet vehicle',
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                        ),
                                      ],
                                    ),
                                  ),
                                  Container(
                                    padding: const EdgeInsets.symmetric(
                                      horizontal: 9,
                                      vertical: 6,
                                    ),
                                    decoration: BoxDecoration(
                                      color: const Color(0xFFE5F5EF),
                                      borderRadius: BorderRadius.circular(16),
                                    ),
                                    child: const Text(
                                      'ACTIVE',
                                      style: TextStyle(
                                        color: Color(0xFF16714C),
                                        fontSize: 11,
                                        fontWeight: FontWeight.w800,
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 14),
                              Row(
                                children: [
                                  const Icon(Icons.speed, size: 18),
                                  const SizedBox(width: 7),
                                  Text(
                                    'Expected mileage: ${vehicle['ownerExpectedMileage'] ?? vehicle['manufacturerMileage'] ?? '—'} km/L',
                                    style: Theme.of(context)
                                        .textTheme
                                        .bodySmall,
                                  ),
                                ],
                              ),
                              const SizedBox(height: 14),
                              OutlinedButton.icon(
                                onPressed: _isProcessingQr
                                    ? null
                                    : () => _selectVehicle(vehicle),
                                icon: const Icon(Icons.qr_code_scanner),
                                label: const Text('Scan vehicle QR'),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              if (_isProcessingQr)
                const Positioned.fill(
                  child: ColoredBox(
                    color: Color(0x660A1C2B),
                    child: Center(child: CircularProgressIndicator()),
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}
