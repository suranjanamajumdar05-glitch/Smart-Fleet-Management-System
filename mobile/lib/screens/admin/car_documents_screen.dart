import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';
import 'vehicle_car_documents_screen.dart';

class CarDocumentsScreen extends StatefulWidget {
  const CarDocumentsScreen({super.key});

  @override
  State<CarDocumentsScreen> createState() => _CarDocumentsScreenState();
}

class _CarDocumentsScreenState extends State<CarDocumentsScreen> {
  late Future<List<FleetVehicle>> _vehicles;

  @override
  void initState() {
    super.initState();
    _loadVehicles();
  }

  void _loadVehicles() => _vehicles = ApiService.getDocumentVehicles();

  Future<void> _open(FleetVehicle vehicle) async {
    final id = vehicle.id;
    if (id == null) return;
    await Navigator.push<void>(
      context,
      MaterialPageRoute<void>(
        builder: (_) => VehicleCarDocumentsScreen(vehicle: vehicle),
      ),
    );
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        backgroundColor: FleetColors.canvas,
        appBar: adminAppBar('Vehicle Documents'),
        body: FutureBuilder<List<FleetVehicle>>(
          future: _vehicles,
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
                      const Icon(Icons.cloud_off, color: FleetColors.amber),
                      const SizedBox(height: 8),
                      Text(snapshot.error.toString(), textAlign: TextAlign.center),
                      TextButton.icon(
                        onPressed: () => setState(_loadVehicles),
                        icon: const Icon(Icons.refresh),
                        label: const Text('Retry'),
                      ),
                    ],
                  ),
                ),
              );
            }
            final vehicles = snapshot.data ?? const <FleetVehicle>[];
            if (vehicles.isEmpty) return adminEmpty('No vehicles are available.');
            return RefreshIndicator(
              onRefresh: () async => setState(_loadVehicles),
              child: ListView(
                padding: const EdgeInsets.only(bottom: 16),
                children: vehicles.map((vehicle) => adminCard(
                  child: ListTile(
                    contentPadding: EdgeInsets.zero,
                    leading: const CircleAvatar(
                      backgroundColor: Color(0xFFEAF2FA),
                      child: Icon(Icons.local_shipping_outlined, color: FleetColors.blue),
                    ),
                    title: Text(vehicle.registration,
                        style: const TextStyle(fontWeight: FontWeight.w700)),
            subtitle: Text('${vehicle.code} - ${vehicle.model ?? 'Vehicle documents'}'),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () => _open(vehicle),
                  ),
                )).toList(),
              ),
            );
          },
        ),
      );
}
