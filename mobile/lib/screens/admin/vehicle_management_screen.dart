import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';
import 'add_vehicle_screen.dart';
import 'edit_vehicle_screen.dart';
import 'vehicle_details_screen.dart';
import 'qr_management_screen.dart';

class VehicleManagementScreen extends StatefulWidget {
  const VehicleManagementScreen({super.key});
  @override
  State<VehicleManagementScreen> createState() =>
      _VehicleManagementScreenState();
}

class _VehicleManagementScreenState extends State<VehicleManagementScreen> {
  String query = '';
  bool _loading = true;
  String? _error;
  List<FleetVehicle> _vehicles = [];

  @override
  void initState() {
    super.initState();
    _loadVehicles();
  }

  Future<void> _loadVehicles() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final vehicles = await ApiService.getVehicles();
      if (!mounted) return;
      setState(() {
        _vehicles = vehicles;
        _loading = false;
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error.toString();
        _loading = false;
      });
    }
  }

  Future<void> _add() async {
    final added = await Navigator.push<bool>(
      context,
      MaterialPageRoute(builder: (_) => const AddVehicleScreen()),
    );
    if (added == true) await _loadVehicles();
  }

  Future<void> _toggleStatus(FleetVehicle vehicle) async {
    final id = vehicle.id;
    if (id == null) {
      _showMessage('The backend did not provide a vehicle ID.');
      return;
    }
    final isActive = vehicle.status?.toUpperCase() == 'ACTIVE';
    try {
      await ApiService.setVehicleStatus(id, isActive ? 'INACTIVE' : 'ACTIVE');
      await _loadVehicles();
    } catch (error) {
      _showMessage(error.toString());
    }
  }

  Future<void> _deleteVehicle(FleetVehicle vehicle) async {
    final id = vehicle.id;
    if (id == null) {
      _showMessage('The backend did not provide a vehicle ID.');
      return;
    }
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Permanently delete vehicle?'),
        content: Text(
          'Delete ${vehicle.registration} (${vehicle.code}) from the database? '
          'This cannot be undone. Vehicles with trip, assignment, evidence, '
          'GPS, or document history cannot be deleted; deactivate those instead.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.red.shade700),
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Delete permanently'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    try {
      await ApiService.deleteVehicle(id);
      if (!mounted) return;
      await _loadVehicles();
      if (!mounted) return;
      _showMessage('Vehicle deleted.');
    } catch (error) {
      if (mounted) _showMessage(error.toString());
    }
  }

  void _showMessage(String message) {
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(message)));
  }

  @override
  Widget build(BuildContext context) {
    final vehicles = _vehicles
        .where(
          (v) => '${v.registration} ${v.code} ${v.qrId}'.toLowerCase().contains(
            query.toLowerCase(),
          ),
        )
        .toList();
    return Scaffold(
      backgroundColor: FleetColors.canvas,
      appBar: adminAppBar('Vehicle Management'),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _add,
        icon: const Icon(Icons.add),
        label: const Text('Add Vehicle'),
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
            child: TextField(
              decoration: adminInput('Search vehicles', icon: Icons.search),
              onChanged: (value) => setState(() => query = value),
            ),
          ),
          Expanded(
            child: _loading
                ? const Center(child: CircularProgressIndicator())
                : _error != null
                ? Center(
                    child: Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          const Icon(Icons.cloud_off, color: FleetColors.amber),
                          const SizedBox(height: 8),
                          Text(_error!, textAlign: TextAlign.center),
                          TextButton.icon(
                            onPressed: _loadVehicles,
                            icon: const Icon(Icons.refresh),
                            label: const Text('Retry'),
                          ),
                        ],
                      ),
                    ),
                  )
                : vehicles.isEmpty
                ? adminEmpty(
                    _vehicles.isEmpty
                        ? 'No vehicles are available.'
                        : 'No vehicles match your search.',
                  )
                : RefreshIndicator(
                    onRefresh: _loadVehicles,
                    child: ListView(
                      padding: const EdgeInsets.only(bottom: 90),
                      children: vehicles
                          .map(
                            (vehicle) => adminCard(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Row(
                                    children: [
                                      const Icon(
                                        Icons.local_shipping_outlined,
                                        color: FleetColors.blue,
                                      ),
                                      const SizedBox(width: 10),
                                      Expanded(
                                        child: Text(
                                          vehicle.registration,
                                          style: const TextStyle(
                                            fontWeight: FontWeight.w700,
                                            fontSize: 16,
                                          ),
                                        ),
                                      ),
                                      Text(
                                        vehicle.status ?? 'Status unknown',
                                        style: TextStyle(
                                          color:
                                              vehicle.status?.toUpperCase() ==
                                                  'ACTIVE'
                                              ? FleetColors.green
                                              : FleetColors.muted,
                                          fontWeight: FontWeight.w600,
                                        ),
                                      ),
                                    ],
                                  ),
                                  const SizedBox(height: 8),
                                  Text(
                                    [
                                          vehicle.code,
                                          [vehicle.manufacturer, vehicle.model]
                                              .where(
                                                (value) =>
                                                    value != null &&
                                                    value.trim().isNotEmpty,
                                              )
                                              .join(' '),
                                        ]
                                        .where((value) => value.isNotEmpty)
                                        .join(' - '),
                                    style: const TextStyle(
                                      color: FleetColors.muted,
                                    ),
                                  ),
                                  if (vehicle.qrId.isNotEmpty)
                                    Text(
                                      'QR: ${vehicle.qrId}',
                                      style: const TextStyle(
                                        color: FleetColors.muted,
                                        fontSize: 12,
                                      ),
                                    ),
                                  const Divider(),
                                  Wrap(
                                    spacing: 4,
                                    children: [
                                      TextButton(
                                        onPressed: () async {
                                          await Navigator.push(
                                            context,
                                            MaterialPageRoute<bool>(
                                              builder: (_) =>
                                                  VehicleDetailsScreen(
                                                    vehicle: vehicle,
                                                  ),
                                            ),
                                          );
                                          if (mounted) await _loadVehicles();
                                        },
                                        child: const Text('Details'),
                                      ),
                                      TextButton(
                                        onPressed: () async {
                                          final changed =
                                              await Navigator.push<bool>(
                                                context,
                                                MaterialPageRoute<bool>(
                                                  builder: (_) =>
                                                      EditVehicleScreen(
                                                        vehicle: vehicle,
                                                      ),
                                                ),
                                              );
                                          if (changed == true && mounted) {
                                            await _loadVehicles();
                                          }
                                        },
                                        child: const Text('Edit'),
                                      ),
                                      TextButton(
                                        onPressed: () async {
                                          final changed =
                                              await Navigator.push<bool>(
                                                context,
                                                MaterialPageRoute<bool>(
                                                  builder: (_) =>
                                                      QRManagementScreen(
                                                        vehicle: vehicle,
                                                      ),
                                                ),
                                              );
                                          if (changed == true && mounted) {
                                            await _loadVehicles();
                                          }
                                        },
                                        child: const Text('QR'),
                                      ),
                                      TextButton(
                                        onPressed: () => _toggleStatus(vehicle),
                                        child: Text(
                                          vehicle.status?.toUpperCase() ==
                                                  'ACTIVE'
                                              ? 'Deactivate'
                                              : 'Activate',
                                        ),
                                      ),
                                      TextButton.icon(
                                        onPressed: () =>
                                            _deleteVehicle(vehicle),
                                        icon: const Icon(Icons.delete_outline),
                                        label: const Text('Delete'),
                                        style: TextButton.styleFrom(
                                          foregroundColor: Colors.red.shade700,
                                        ),
                                      ),
                                    ],
                                  ),
                                ],
                              ),
                            ),
                          )
                          .toList(),
                    ),
                  ),
          ),
        ],
      ),
    );
  }
}
