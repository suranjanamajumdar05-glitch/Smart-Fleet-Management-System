import 'package:flutter/material.dart';
import 'qr_scanner_screen.dart';
import 'start_trip_evidence_screen.dart';
import 'package:camera/camera.dart';

class VehicleSelectionScreen extends StatelessWidget {
  final CameraDescription camera;

  const VehicleSelectionScreen({
    super.key,
    required this.camera,
  });

  @override
  Widget build(BuildContext context) {
    // Temporary sample vehicle data
    final List<Map<String, dynamic>> vehicles = [
      {
        'vehicleNumber': 'WB-23-A-1023',
        'model': 'Tata 407',
        'expectedMileage': 10.0,
      },
      {
        'vehicleNumber': 'WB-24-B-4521',
        'model': 'Ashok Leyland',
        'expectedMileage': 8.0,
      },
      {
        'vehicleNumber': 'WB-12-C-7821',
        'model': 'BharatBenz',
        'expectedMileage': 7.5,
      },
    ];

    return Scaffold(
      appBar: AppBar(
        title: const Text('Select Vehicle'),
      ),
      body: ListView.builder(
        padding: const EdgeInsets.all(16),
        itemCount: vehicles.length,
        itemBuilder: (context, index) {
          final vehicle = vehicles[index];

          return Card(
            margin: const EdgeInsets.only(bottom: 16),
            child: ListTile(
              leading: const Icon(
                Icons.local_shipping,
                size: 40,
              ),
              title: Text(
                vehicle['vehicleNumber'],
                style: const TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.bold,
                ),
              ),
              subtitle: Text(
                '${vehicle['model']}\n'
                'Expected Mileage: ${vehicle['expectedMileage']} km/L',
              ),
              isThreeLine: true,
              trailing: const Icon(
                Icons.arrow_forward_ios,
              ),
              onTap: () async {
                // Vehicle selected by the driver
                final String selectedVehicle =
                    vehicle['vehicleNumber'];

                // Open QR scanner
                final String? qrValue = await Navigator.push(
                  context,
                  MaterialPageRoute(
                    builder: (context) => const QrScannerScreen(),
                  ),
                );

                // No QR was scanned
                if (qrValue == null) {
                  return;
                }

                // Compare QR with selected vehicle
                if (qrValue == selectedVehicle) {
                  // QR matches selected vehicle
                  Navigator.push(
                      context,
                      MaterialPageRoute(
                        builder: (context) => StartTripEvidenceScreen(
                          vehicleNumber: selectedVehicle,
                          camera: camera,
                        ),
                      ),
                    );
                } else {
                  // QR does not match selected vehicle
                  ScaffoldMessenger.of(context).showSnackBar(
                    SnackBar(
                      content: Text(
                        'QR does not match selected vehicle '
                        '($selectedVehicle)',
                      ),
                    ),
                  );
                }
              },
            ),
          );
        },
      ),
    );
  }
}