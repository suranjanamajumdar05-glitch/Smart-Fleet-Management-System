import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';
import 'add_driver_screen.dart';
import 'driver_details_screen.dart';

class DriverManagementScreen extends StatefulWidget {
  const DriverManagementScreen({super.key});
  @override
  State<DriverManagementScreen> createState() => _DriverManagementScreenState();
}

class _DriverManagementScreenState extends State<DriverManagementScreen> {
  String query = '';
  bool _loading = true;
  String? _error;
  List<FleetDriver> _drivers = [];

  @override
  void initState() {
    super.initState();
    _loadDrivers();
  }

  Future<void> _loadDrivers() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final drivers = await ApiService.getDrivers();
      if (!mounted) return;
      setState(() {
        _drivers = drivers;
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

  Future<void> _openAddDriver() async {
    final added = await Navigator.push<bool>(
      context,
      MaterialPageRoute<bool>(builder: (_) => const AddDriverScreen()),
    );
    if (added == true && mounted) {
      await _loadDrivers();
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Driver added successfully.')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final drivers = _drivers
        .where(
          (driver) => '${driver.name} ${driver.username} ${driver.driverCode}'
              .toLowerCase()
              .contains(query.toLowerCase()),
        )
        .toList();
    return Scaffold(
      backgroundColor: FleetColors.canvas,
      appBar: adminAppBar(
        'Driver Management',
        actions: [
          IconButton(
            tooltip: 'Add Driver',
            icon: const Icon(Icons.add),
            onPressed: _openAddDriver,
          ),
          IconButton(
            tooltip: 'Refresh drivers',
            icon: const Icon(Icons.refresh),
            onPressed: _loadDrivers,
          ),
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
            child: TextField(
              decoration: adminInput('Search drivers', icon: Icons.search),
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
                            onPressed: _loadDrivers,
                            icon: const Icon(Icons.refresh),
                            label: const Text('Retry'),
                          ),
                        ],
                      ),
                    ),
                  )
                : drivers.isEmpty
                ? adminEmpty(
                    _drivers.isEmpty
                        ? 'No drivers are available.'
                        : 'No drivers match your search.',
                  )
                : RefreshIndicator(
                    onRefresh: _loadDrivers,
                    child: ListView(
                      padding: const EdgeInsets.only(bottom: 16),
                      children: drivers.map((driver) {
                        return adminCard(
                          child: ListTile(
                            contentPadding: EdgeInsets.zero,
                            leading: const CircleAvatar(
                              child: Icon(Icons.person_outline),
                            ),
                            title: Text(
                              driver.name,
                              style: const TextStyle(
                                fontWeight: FontWeight.w700,
                              ),
                            ),
                            subtitle: Text('Username: ${driver.username}'),
                            isThreeLine: false,
                            trailing: const Icon(Icons.chevron_right),
                            onTap: () => Navigator.push(
                              context,
                              MaterialPageRoute<void>(
                                builder: (_) =>
                                    DriverDetailsScreen(driver: driver),
                              ),
                            ),
                          ),
                        );
                      }).toList(),
                    ),
                  ),
          ),
        ],
      ),
    );
  }
}
