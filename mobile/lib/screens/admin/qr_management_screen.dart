import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';

class QRManagementScreen extends StatefulWidget {
  const QRManagementScreen({super.key, required this.vehicle});
  final FleetVehicle vehicle;
  @override
  State<QRManagementScreen> createState() => _QRManagementScreenState();
}

class _QRManagementScreenState extends State<QRManagementScreen> {
  final _controller = TextEditingController();
  bool _loading = true;
  bool _saving = false;
  String? _error;
  FleetQrCode? _qrCode;

  @override
  void initState() {
    super.initState();
    _controller.text = widget.vehicle.qrId;
    _loadQrCode();
  }

  Future<void> _loadQrCode() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final codes = await ApiService.getQrCodes();
      if (!mounted) return;
      final matchingCodes = codes
          .where((item) => item.vehicleId == widget.vehicle.id)
          .toList();
      final code = matchingCodes.isEmpty ? null : matchingCodes.first;
      setState(() {
        _qrCode = code;
        _controller.text = code?.qrIdentifier ?? '';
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

  Future<void> _createQrCode() async {
    final vehicleId = widget.vehicle.id;
    final identifier = _controller.text.trim().toUpperCase();
    if (vehicleId == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('The backend did not provide a vehicle ID.'),
        ),
      );
      return;
    }
    if (identifier.isEmpty) {
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(const SnackBar(content: Text('Enter a QR identifier.')));
      return;
    }
    setState(() => _saving = true);
    try {
      await ApiService.createQrCode(
        vehicleId: vehicleId,
        qrIdentifier: identifier,
      );
      if (!mounted) return;
      ScaffoldMessenger.of(context)
          .showSnackBar(const SnackBar(content: Text('QR record created.')));
      Navigator.pop(context, true);
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(error.toString())));
      }
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('QR Management'),
    body: ListView(
      padding: const EdgeInsets.symmetric(vertical: 12),
      children: [
        adminCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                widget.vehicle.registration,
                style: const TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.bold,
                ),
              ),
              Text(
                widget.vehicle.code,
                style: const TextStyle(color: FleetColors.muted),
              ),
            ],
          ),
        ),
        adminSection('QR association'),
        adminCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'QR identifier',
                style: TextStyle(fontWeight: FontWeight.w600),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _controller,
                decoration: adminInput('QR identifier', icon: Icons.qr_code_2),
                readOnly: _qrCode != null || _saving || _loading,
              ),
              const SizedBox(height: 8),
              Text(
                'Vehicle code: ${widget.vehicle.code}',
                style: const TextStyle(color: FleetColors.muted),
              ),
              if (_loading)
                const Padding(
                  padding: EdgeInsets.only(top: 12),
                  child: LinearProgressIndicator(),
                ),
              if (_error != null) ...[
                const SizedBox(height: 8),
                Text(_error!, style: const TextStyle(color: Colors.red)),
                TextButton.icon(
                  onPressed: _loadQrCode,
                  icon: const Icon(Icons.refresh),
                  label: const Text('Retry'),
                ),
              ],
              if (!_loading && _error == null && _qrCode == null) ...[
                const SizedBox(height: 12),
                FilledButton.icon(
                  onPressed: _saving ? null : _createQrCode,
                  icon: _saving
                      ? const SizedBox(
                          width: 18,
                          height: 18,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : const Icon(Icons.qr_code_2),
                  label: const Text('Register QR'),
                ),
              ],
              if (_qrCode != null)
                const Padding(
                  padding: EdgeInsets.only(top: 12),
                  child: Text('This vehicle already has a QR record.'),
                ),
            ],
          ),
        ),
      ],
    ),
  );
}
