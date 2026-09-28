import 'package:flutter/material.dart';

import 'admin_data.dart';
import 'admin_widgets.dart';
import '../../services/api_service.dart';

class EvidenceFuelScreen extends StatefulWidget {
  const EvidenceFuelScreen({super.key});

  @override
  State<EvidenceFuelScreen> createState() => _EvidenceFuelScreenState();
}

class _EvidenceFuelScreenState extends State<EvidenceFuelScreen> {
  late Future<List<AdminEvidenceRecord>> _evidence;

  @override
  void initState() {
    super.initState();
    _load();
  }

  void _load() => _evidence = ApiService.getAdminEvidence();

  Future<void> _refresh() async {
    setState(_load);
    await _evidence;
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Trip Evidence'),
    body: FutureBuilder<List<AdminEvidenceRecord>>(
      future: _evidence,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text('Could not load evidence: ${snapshot.error}'),
                TextButton.icon(
                  onPressed: () => setState(_load),
                  icon: const Icon(Icons.refresh),
                  label: const Text('Retry'),
                ),
              ],
            ),
          );
        }
        final records = snapshot.data ?? const <AdminEvidenceRecord>[];
        return RefreshIndicator(
          onRefresh: _refresh,
          child: records.isEmpty
              ? ListView(children: [adminEmpty('No trip evidence has been uploaded.')])
              : ListView(
                  padding: const EdgeInsets.only(bottom: 16),
                  children: [
                    adminSection('Start and end dashboard evidence'),
                    ...records.map(_evidenceCard),
                  ],
                ),
        );
      },
    ),
  );

  Widget _evidenceCard(AdminEvidenceRecord evidence) => adminCard(
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Icon(
              evidence.type == 'START_DASHBOARD'
                  ? Icons.play_circle_outline
                  : Icons.stop_circle_outlined,
              color: FleetColors.blue,
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                'Trip #${evidence.tripId} · ${evidence.type.replaceAll('_', ' ')}',
                style: const TextStyle(fontWeight: FontWeight.w700),
              ),
            ),
            adminStatus(
              evidence.analysisStatus,
              good: evidence.analysisStatus == 'VERIFIED',
            ),
          ],
        ),
        const SizedBox(height: 8),
        Text('${evidence.driverName} · ${evidence.registrationNumber} (${evidence.vehicleCode})'),
        const Divider(height: 22),
        Row(
          children: [
            Expanded(child: adminInfo('Odometer', _reading(evidence.odometerReading, 'km'))),
            Expanded(child: adminInfo('Fuel remaining', _reading(evidence.fuelLevel, '%'))),
          ],
        ),
        adminInfo('Evidence record', '#${evidence.id} · ${evidence.evidenceStatus}'),
        if (evidence.fileUrl.isNotEmpty) ...[
          const SizedBox(height: 10),
          ClipRRect(
            borderRadius: BorderRadius.circular(12),
            child: Image.network(
              ApiService.evidenceImageUrl(evidence.fileUrl),
              headers: ApiService.adminAuthorizationHeaders,
              height: 170,
              width: double.infinity,
              fit: BoxFit.cover,
              errorBuilder: (_, _, _) => Container(
                height: 90,
                alignment: Alignment.center,
                color: const Color(0xFFEAF2FA),
                child: const Text('Evidence image could not be loaded'),
              ),
            ),
          ),
        ],
      ],
    ),
  );

  String _reading(String? value, String unit) =>
      value == null || value.trim().isEmpty ? 'Not available' : '$value $unit';
}
