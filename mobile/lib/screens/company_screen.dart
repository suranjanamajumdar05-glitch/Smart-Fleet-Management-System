import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

import 'admin/admin_dashboard_screen.dart';

class CompanyDashboardScreen extends StatelessWidget {
  final CameraDescription camera;

  const CompanyDashboardScreen({super.key, required this.camera});

  @override
  Widget build(BuildContext context) => AdminDashboardScreen(camera: camera);
}
