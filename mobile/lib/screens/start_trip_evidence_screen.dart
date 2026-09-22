import 'dart:io';

import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'camera_screen.dart';

class StartTripEvidenceScreen extends StatefulWidget {
  final String vehicleNumber;
  final CameraDescription camera;

  const StartTripEvidenceScreen({
    super.key,
    required this.vehicleNumber,
    required this.camera,
  });

  @override
  State<StartTripEvidenceScreen> createState() =>
      _StartTripEvidenceScreenState();
}

class _StartTripEvidenceScreenState
    extends State<StartTripEvidenceScreen> {
  String? odometerImagePath;

  final TextEditingController originController =
      TextEditingController();

  final TextEditingController destinationController =
      TextEditingController();

  @override
  void dispose() {
    originController.dispose();
    destinationController.dispose();
    super.dispose();
  }

  Future<void> takeOdometerPhoto() async {
    final String? imagePath = await Navigator.push(
      context,
      MaterialPageRoute(
        builder: (context) => CameraScreen(
          camera: widget.camera,
        ),
      ),
    );

    if (imagePath != null) {
      setState(() {
        odometerImagePath = imagePath;
      });
    }
  }

  void startTrip() {
    final String origin = originController.text.trim();
    final String destination =
        destinationController.text.trim();

    if (odometerImagePath == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text(
            'Please capture the odometer photo first.',
          ),
        ),
      );
      return;
    }

    if (origin.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text(
            'Please enter the origin.',
          ),
        ),
      );
      return;
    }

    if (destination.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text(
            'Please enter the destination.',
          ),
        ),
      );
      return;
    }

    print('========== TRIP DATA ==========');
    print('Vehicle: ${widget.vehicleNumber}');
    print('Origin: $origin');
    print('Destination: $destination');
    print('Odometer Image: $odometerImagePath');
    print('================================');

    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(
        content: Text(
          'Trip information is ready.',
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Start Trip Evidence'),
      ),

      body: SafeArea(
        child: SingleChildScrollView(
          child: Padding(
            padding: const EdgeInsets.all(20),

            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                // Vehicle number
                Text(
                  'Vehicle: ${widget.vehicleNumber}',
                  style: const TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.bold,
                  ),
                ),

                const SizedBox(height: 10),

                const Text(
                  'Capture the required evidence before starting the trip.',
                  style: TextStyle(
                    fontSize: 16,
                  ),
                ),

                const SizedBox(height: 30),

                // Odometer photo button
                ElevatedButton(
                  onPressed: takeOdometerPhoto,
                  child: Text(
                    odometerImagePath == null
                        ? 'Take Odometer Photo'
                        : 'Retake Odometer Photo',
                  ),
                ),

                const SizedBox(height: 20),

                // Captured odometer photo
                if (odometerImagePath != null) ...[
                  const Text(
                    'Captured Odometer Evidence',
                    style: TextStyle(
                      fontSize: 18,
                      fontWeight: FontWeight.bold,
                    ),
                  ),

                  const SizedBox(height: 10),

                  ClipRRect(
                    borderRadius: BorderRadius.circular(12),
                    child: Image.file(
                      File(odometerImagePath!),
                      width: double.infinity,
                      fit: BoxFit.contain,
                    ),
                  ),

                  const SizedBox(height: 20),
                ],

                // Origin
                TextField(
                  controller: originController,
                  textInputAction: TextInputAction.next,
                  decoration: const InputDecoration(
                    labelText: 'Origin',
                    hintText: 'e.g. Kolkata',
                    border: OutlineInputBorder(),
                  ),
                ),

                const SizedBox(height: 15),

                // Destination
                TextField(
                  controller: destinationController,
                  textInputAction: TextInputAction.done,
                  decoration: const InputDecoration(
                    labelText: 'Destination',
                    hintText: 'e.g. Durgapur',
                    border: OutlineInputBorder(),
                  ),
                ),

                const SizedBox(height: 30),

                // Start trip
                ElevatedButton(
                  onPressed: startTrip,
                  child: const Text(
                    'Start Trip',
                  ),
                ),

                // Extra bottom space
                const SizedBox(height: 20),
              ],
            ),
          ),
        ),
      ),
    );
  }
}