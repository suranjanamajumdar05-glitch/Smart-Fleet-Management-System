import 'package:flutter/material.dart';

import 'admin_data.dart';
import 'admin_widgets.dart';

class DriverDetailsScreen extends StatelessWidget {
  const DriverDetailsScreen({super.key, required this.driver});
  final FleetDriver driver;
  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Driver Details'),
    body: ListView(
      padding: const EdgeInsets.symmetric(vertical: 12),
      children: [
        adminCard(
          child: Column(
            children: [
              const CircleAvatar(
                radius: 32,
                child: Icon(Icons.person_outline, size: 32),
              ),
              const SizedBox(height: 12),
              Text(
                driver.name,
                style: const TextStyle(
                  fontSize: 20,
                  fontWeight: FontWeight.bold,
                  color: FleetColors.navy,
                ),
              ),
              Text('Username: ${driver.username}', style: const TextStyle(color: FleetColors.muted)),
            ],
          ),
        ),
        adminSection('Driver information'),
        adminCard(child: adminInfo('Username', driver.username)),
      ],
    ),
  );
}
