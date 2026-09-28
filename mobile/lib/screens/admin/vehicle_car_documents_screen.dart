import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';
import 'car_document_file_picker.dart';

class VehicleCarDocumentsScreen extends StatefulWidget {
  const VehicleCarDocumentsScreen({super.key, required this.vehicle});

  final FleetVehicle vehicle;

  @override
  State<VehicleCarDocumentsScreen> createState() =>
      _VehicleCarDocumentsScreenState();
}

class _VehicleCarDocumentsScreenState extends State<VehicleCarDocumentsScreen> {
  late Future<List<CarDocumentMetadata>> _documents;

  @override
  void initState() {
    super.initState();
    _loadDocuments();
  }

  void _loadDocuments() {
    final id = widget.vehicle.id;
    _documents = id == null
        ? Future.error(
            const ApiException('The backend did not provide a vehicle ID.'),
          )
        : ApiService.getCarDocuments(id);
  }

  Future<void> _refresh() async {
    setState(_loadDocuments);
    await _documents;
  }

  Future<void> _openDocument(CarDocumentMetadata document) async {
    final id = widget.vehicle.id;
    if (id == null || !document.uploaded) return;
    try {
      await openAdminPdf(
        ApiService.carDocumentPdfUrl(id, document.type),
        headers: ApiService.carDocumentPdfHeaders,
      );
    } catch (error) {
      if (!mounted) return;
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(error.toString())));
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Vehicle Documents'),
    body: FutureBuilder<List<CarDocumentMetadata>>(
      future: _documents,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return Center(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  const Icon(Icons.cloud_off, color: FleetColors.amber),
                  const SizedBox(height: 8),
                  Text(snapshot.error.toString(), textAlign: TextAlign.center),
                  TextButton.icon(
                    onPressed: () => setState(_loadDocuments),
                    icon: const Icon(Icons.refresh),
                    label: const Text('Retry'),
                  ),
                ],
              ),
            ),
          );
        }
        final documents = snapshot.data ?? const <CarDocumentMetadata>[];
        return RefreshIndicator(
          onRefresh: _refresh,
          child: ListView(
            padding: const EdgeInsets.only(bottom: 16),
            children: [
              adminSection(widget.vehicle.registration),
              ...documents.map(
                (document) => adminCard(
                  child: Column(
                    children: [
                      ListTile(
                        contentPadding: EdgeInsets.zero,
                        leading: CircleAvatar(
                          backgroundColor: document.uploaded
                              ? const Color(0xFFE7F5EC)
                              : const Color(0xFFEAF2FA),
                          child: Icon(
                            document.uploaded
                                ? Icons.picture_as_pdf
                                : Icons.description_outlined,
                            color: document.uploaded
                                ? FleetColors.green
                                : FleetColors.blue,
                          ),
                        ),
                        title: Text(
                          document.type.label,
                          style: const TextStyle(fontWeight: FontWeight.w700),
                        ),
                        subtitle: Text(
                          document.uploaded
                              ? '${document.originalFilename ?? 'PDF'}  •  ${_formatBytes(document.fileSizeBytes ?? 0)}'
                              : 'Not uploaded',
                        ),
                        onTap: document.uploaded
                            ? () => _openDocument(document)
                            : null,
                      ),
                      if (document.uploaded)
                        Align(
                          alignment: Alignment.centerRight,
                          child: TextButton.icon(
                            onPressed: () => _openDocument(document),
                            icon: const Icon(Icons.open_in_new),
                            label: const Text('Open PDF'),
                          ),
                        ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        );
      },
    ),
  );

  String _formatBytes(int bytes) {
    if (bytes < 1024) return '$bytes B';
    if (bytes < 1024 * 1024) return '${(bytes / 1024).toStringAsFixed(1)} KB';
    return '${(bytes / (1024 * 1024)).toStringAsFixed(1)} MB';
  }
}
