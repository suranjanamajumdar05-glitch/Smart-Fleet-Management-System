import 'package:flutter/material.dart';

import 'admin_data.dart';
import 'admin_widgets.dart';
import '../../services/api_service.dart';

class VehicleForm extends StatefulWidget {
  const VehicleForm({super.key, this.vehicle});
  final FleetVehicle? vehicle;
  @override
  State<VehicleForm> createState() => _VehicleFormState();
}

class _VehicleFormState extends State<VehicleForm> {
  final _formKey = GlobalKey<FormState>();
  late final TextEditingController _registration,
      _code,
      _manufacturer,
      _model,
      _qrId;
  bool _saving = false;
  @override
  void initState() {
    super.initState();
    final v = widget.vehicle;
    _registration = TextEditingController(text: v?.registration ?? '');
    _code = TextEditingController(text: v?.code ?? '');
    _manufacturer = TextEditingController(text: v?.manufacturer ?? '');
    _model = TextEditingController(text: v?.model ?? '');
    _qrId = TextEditingController(text: v?.qrId ?? '');
  }

  @override
  void dispose() {
    _registration.dispose();
    _code.dispose();
    _manufacturer.dispose();
    _model.dispose();
    _qrId.dispose();
    super.dispose();
  }

  String? _required(String? value) =>
      value == null || value.trim().isEmpty ? 'This field is required' : null;
  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;
    final previous = widget.vehicle;
    final registration = _registration.text.trim().toUpperCase();
    final code = _code.text.trim().toUpperCase();
    final manufacturer = _manufacturer.text.trim();
    final model = _model.text.trim();
    final qrId = _qrId.text.trim().toUpperCase();
    setState(() => _saving = true);
    try {
      if (previous == null) {
        final created = await ApiService.createVehicle({
          'registrationNumber': registration,
          'vehicleCode': code,
          'manufacturer': manufacturer,
          'model': model,
          'status': 'ACTIVE',
        });
        final id = created.id;
        if (id == null) {
          throw const ApiException(
            'Vehicle was saved, but the backend did not return its ID. QR registration was skipped.',
          );
        }
        try {
          await ApiService.createQrCode(vehicleId: id, qrIdentifier: qrId);
        } catch (error) {
          if (!mounted) return;
          ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(
              content: Text(
                'Vehicle saved, but QR registration failed: $error',
              ),
              duration: const Duration(seconds: 7),
            ),
          );
          Navigator.pop(context, true);
          return;
        }
      } else {
        final id = previous.id;
        if (id == null) {
          throw const ApiException('The backend did not provide a vehicle ID.');
        }
        final payload = previous.toJson()
          ..['registrationNumber'] = registration
          ..['vehicleCode'] = code
          ..['manufacturer'] = manufacturer
          ..['model'] = model;
        await ApiService.updateVehicle(id, payload);
        if (previous.qrId.isEmpty) {
          try {
            await ApiService.createQrCode(vehicleId: id, qrIdentifier: qrId);
          } catch (error) {
            if (!mounted) return;
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(
                content: Text(
                  'Vehicle saved, but QR registration failed: $error',
                ),
                duration: const Duration(seconds: 7),
              ),
            );
            Navigator.pop(context, true);
            return;
          }
        }
      }
      if (!mounted) return;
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
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar(
      widget.vehicle == null ? 'Add Vehicle' : 'Edit Vehicle',
    ),
    body: Form(
      key: _formKey,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          TextFormField(
            controller: _registration,
            decoration: adminInput(
              'Registration number',
              icon: Icons.confirmation_number_outlined,
            ),
            validator: _required,
            textCapitalization: TextCapitalization.characters,
          ),
          const SizedBox(height: 14),
          TextFormField(
            controller: _code,
            decoration: adminInput('Vehicle code'),
            validator: _required,
          ),
          const SizedBox(height: 14),
          TextFormField(
            controller: _manufacturer,
            decoration: adminInput('Manufacturer'),
            validator: _required,
            textCapitalization: TextCapitalization.words,
          ),
          const SizedBox(height: 14),
          TextFormField(
            controller: _model,
            decoration: adminInput('Model'),
            validator: _required,
            textCapitalization: TextCapitalization.words,
          ),
          const SizedBox(height: 14),
          TextFormField(
            controller: _qrId,
            decoration: adminInput('QR identifier'),
            validator: _required,
            readOnly: widget.vehicle?.qrId.isNotEmpty == true,
          ),
          const SizedBox(height: 16),
          FilledButton(
            onPressed: _saving ? null : _save,
            child: _saving
                ? const SizedBox(
                    width: 20,
                    height: 20,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : Text(
                    widget.vehicle == null ? 'Save Vehicle' : 'Save Changes',
                  ),
          ),
          TextButton(
            onPressed: _saving ? null : () => Navigator.pop(context),
            child: const Text('Cancel'),
          ),
        ],
      ),
    ),
  );
}
