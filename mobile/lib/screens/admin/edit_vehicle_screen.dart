import 'package:flutter/material.dart';

import 'admin_data.dart';
import 'vehicle_form.dart';

class EditVehicleScreen extends StatelessWidget {
  const EditVehicleScreen({super.key, required this.vehicle});
  final FleetVehicle vehicle;
  @override
  Widget build(BuildContext context) => VehicleForm(vehicle: vehicle);
}
