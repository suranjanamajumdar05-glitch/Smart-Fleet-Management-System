import 'package:flutter/material.dart';
import 'vehicle_selection_screen.dart';
import 'package:camera/camera.dart';

class DriverHomeScreen extends StatelessWidget {
  final CameraDescription camera;

  const DriverHomeScreen({
    super.key,
    required this.camera,
  });
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Driver Home'),
      ),

      body: Center(
        child: ElevatedButton(
          onPressed: () {
            Navigator.push(
              context,
              MaterialPageRoute(
                builder: (context) => VehicleSelectionScreen(camera: camera),
              ),
            );
          },
          child: const Text('Start Trip'),
        ),
      ),
    );
  }
}