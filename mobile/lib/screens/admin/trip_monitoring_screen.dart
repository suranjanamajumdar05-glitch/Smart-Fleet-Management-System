import 'package:flutter/material.dart';

import 'admin_data.dart';
import 'admin_widgets.dart';

class TripMonitoringScreen extends StatefulWidget {
  const TripMonitoringScreen({super.key});
  @override
  State<TripMonitoringScreen> createState() => _TripMonitoringScreenState();
}

class _TripMonitoringScreenState extends State<TripMonitoringScreen>
    with SingleTickerProviderStateMixin {
  late final TabController _tabs = TabController(length: 2, vsync: this);
  @override
  void dispose() {
    _tabs.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: AppBar(
      title: const Text(
        'Trip Monitoring',
        style: TextStyle(fontWeight: FontWeight.w700, color: FleetColors.navy),
      ),
      bottom: TabBar(
        controller: _tabs,
        labelColor: FleetColors.blue,
        tabs: const [
          Tab(text: 'Active Trips'),
          Tab(text: 'Completed Trips'),
        ],
      ),
    ),
    body: TabBarView(
      controller: _tabs,
      children: [adminEmpty('No trips available'), adminEmpty('No trips available')],
    ),
  );
}
