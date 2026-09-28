import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';
import 'edit_vehicle_screen.dart';
import 'qr_management_screen.dart';

class VehicleDetailsScreen extends StatefulWidget {
  const VehicleDetailsScreen({super.key, required this.vehicle});
  final FleetVehicle vehicle;

  @override
  State<VehicleDetailsScreen> createState() => _VehicleDetailsScreenState();
}

class _VehicleDetailsScreenState extends State<VehicleDetailsScreen> {
  late Future<FleetVehicle> _vehicle;

  @override
  void initState() {
    super.initState();
    _reload();
  }

  void _reload() {
    final id = widget.vehicle.id;
    _vehicle = id == null
        ? Future.error(const ApiException('Vehicle ID is missing.'))
        : ApiService.getVehicle(id);
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Vehicle Details'),
    body: FutureBuilder<FleetVehicle>(
      future: _vehicle,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError || !snapshot.hasData) {
          return Center(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    snapshot.error?.toString() ??
                        'Vehicle details unavailable.',
                    textAlign: TextAlign.center,
                  ),
                  TextButton.icon(
                    onPressed: () => setState(_reload),
                    icon: const Icon(Icons.refresh),
                    label: const Text('Retry'),
                  ),
                ],
              ),
            ),
          );
        }
        final vehicle = snapshot.data!;
        return ListView(
          padding: const EdgeInsets.symmetric(vertical: 12),
          children: [
            adminCard(
              child: Column(
                children: [
                  const CircleAvatar(
                    radius: 30,
                    child: Icon(Icons.local_shipping_outlined, size: 30),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    vehicle.registration,
                    style: const TextStyle(
                      fontWeight: FontWeight.bold,
                      fontSize: 20,
                      color: FleetColors.navy,
                    ),
                  ),
                  Text(
                    vehicle.code,
                    style: const TextStyle(color: FleetColors.muted),
                  ),
                ],
              ),
            ),
            adminSection('Vehicle information'),
            adminCard(
              child: Column(
                children: [
                  adminInfo('Registration', vehicle.registration),
                  adminInfo('Vehicle code', vehicle.code),
                  adminInfo('Status', vehicle.status ?? 'Not set'),
                  if (vehicle.manufacturer?.isNotEmpty == true)
                    adminInfo('Manufacturer', vehicle.manufacturer!),
                  if (vehicle.model?.isNotEmpty == true)
                    adminInfo('Model', vehicle.model!),
                  if (vehicle.manufactureYear != null)
                    adminInfo('Manufacture year', '${vehicle.manufactureYear}'),
                  if (vehicle.fuelType?.isNotEmpty == true)
                    adminInfo('Fuel type', vehicle.fuelType!),
                ],
              ),
            ),
            adminSection('QR association'),
            adminCard(
              child: Column(
                children: [
                  adminInfo(
                    'QR identifier',
                    vehicle.qrId.isEmpty ? 'Not registered' : vehicle.qrId,
                  ),
                  Align(
                    alignment: Alignment.centerRight,
                    child: TextButton.icon(
                      onPressed: () async {
                        final changed = await Navigator.push<bool>(
                          context,
                          MaterialPageRoute<bool>(
                            builder: (_) =>
                                QRManagementScreen(vehicle: vehicle),
                          ),
                        );
                        if (changed == true && mounted) setState(_reload);
                      },
                      icon: const Icon(Icons.qr_code),
                      label: const Text('QR Management'),
                    ),
                  ),
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                children: [
                  FilledButton.icon(
                    onPressed: () async {
                      final changed = await Navigator.push<bool>(
                        context,
                        MaterialPageRoute<bool>(
                          builder: (_) => EditVehicleScreen(vehicle: vehicle),
                        ),
                      );
                      if (changed == true && mounted) setState(_reload);
                    },
                    icon: const Icon(Icons.edit_outlined),
                    label: const Text('Edit Vehicle'),
                  ),
                ],
              ),
            ),
          ],
        );
      },
    ),
  );
}
