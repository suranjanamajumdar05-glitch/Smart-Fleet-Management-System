import 'package:flutter/material.dart';

import '../../services/api_service.dart';
import 'admin_data.dart';
import 'admin_widgets.dart';

class AddDriverScreen extends StatefulWidget {
  const AddDriverScreen({super.key});

  @override
  State<AddDriverScreen> createState() => _AddDriverScreenState();
}

class _AddDriverScreenState extends State<AddDriverScreen> {
  final _formKey = GlobalKey<FormState>();
  final _driverCode = TextEditingController();
  final _fullName = TextEditingController();
  final _licenseNumber = TextEditingController();
  final _phone = TextEditingController();
  final _address = TextEditingController();
  final _username = TextEditingController();
  final _password = TextEditingController();
  final _confirmPassword = TextEditingController();
  List<DriverUserOption> _accounts = [];
  DriverUserOption? _selectedAccount;
  DateTime? _licenseExpiry;
  DateTime _joiningDate = DateTime.now();
  bool _loadingAccounts = true;
  bool _saving = false;
  bool _createAccount = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadAccounts();
  }

  @override
  void dispose() {
    _driverCode.dispose();
    _fullName.dispose();
    _licenseNumber.dispose();
    _phone.dispose();
    _address.dispose();
    _username.dispose();
    _password.dispose();
    _confirmPassword.dispose();
    super.dispose();
  }

  Future<void> _loadAccounts() async {
    setState(() {
      _loadingAccounts = true;
      _error = null;
    });
    try {
      final accounts = await ApiService.getAvailableDriverUsers();
      if (!mounted) return;
      setState(() {
        _accounts = accounts;
        _selectedAccount = accounts.isEmpty ? null : accounts.first;
        _loadingAccounts = false;
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error.toString();
        _loadingAccounts = false;
      });
    }
  }

  Future<void> _chooseDate({required bool isExpiry}) async {
    final today = DateTime.now();
    final initial = isExpiry ? (_licenseExpiry ?? today) : _joiningDate;
    final selected = await showDatePicker(
      context: context,
      initialDate: initial,
      firstDate: DateTime(1950),
      lastDate: DateTime(2100),
    );
    if (selected == null || !mounted) return;
    setState(() {
      if (isExpiry) {
        _licenseExpiry = selected;
      } else {
        _joiningDate = selected;
      }
    });
  }

  String _dateText(DateTime? value) {
    if (value == null) return 'Select date';
    final month = value.month.toString().padLeft(2, '0');
    final day = value.day.toString().padLeft(2, '0');
    return '${value.year}-$month-$day';
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate() ||
        (!_createAccount && _selectedAccount == null)) {
      return;
    }
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final details = {
          'driverCode': _driverCode.text.trim(),
          'fullName': _fullName.text.trim(),
          'licenseNumber': _optional(_licenseNumber.text),
          'licenseExpiry': _licenseExpiry == null
              ? null
              : _dateText(_licenseExpiry),
          'phone': _optional(_phone.text),
          'address': _optional(_address.text),
          'joiningDate': _dateText(_joiningDate),
          'status': 'ACTIVE',
        };
      if (_createAccount) {
        await ApiService.createDriverWithAccount(
          username: _username.text.trim(),
          password: _password.text,
          details: details,
        );
      } else {
        await ApiService.createDriver(
          userId: _selectedAccount!.id,
          details: details,
        );
      }
      if (!mounted) return;
      Navigator.pop(context, true);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error.toString();
        _saving = false;
      });
    }
  }

  String? _optional(String value) => value.trim().isEmpty ? null : value.trim();

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: FleetColors.canvas,
    appBar: adminAppBar('Add Driver'),
    body: _loadingAccounts
        ? const Center(child: CircularProgressIndicator())
        : Form(
            key: _formKey,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(0, 4, 0, 24),
              children: [
                adminSection('Driver login account'),
                adminCard(
                  child: Column(
                    children: [
                      SwitchListTile.adaptive(
                        contentPadding: EdgeInsets.zero,
                        title: const Text('Create a new login account'),
                        subtitle: const Text('The driver can use this username and password to sign in.'),
                        value: _createAccount,
                        onChanged: _saving ? null : (value) => setState(() => _createAccount = value),
                      ),
                      if (_createAccount) ...[
                        TextFormField(
                          controller: _username,
                          decoration: adminInput('Driver username'),
                          validator: (value) => value == null || value.trim().length < 3
                              ? 'Username must be at least 3 characters'
                              : value.trim().length > 100 ? 'Username is too long' : null,
                        ),
                        const SizedBox(height: 12),
                        TextFormField(
                          controller: _password,
                          decoration: adminInput('Temporary password'),
                          obscureText: true,
                          validator: (value) => value == null || value.length < 12
                              ? 'Use at least 12 characters'
                              : value.length > 72 ? 'Password is too long (maximum 72 characters)' : null,
                        ),
                        const SizedBox(height: 12),
                        TextFormField(
                          controller: _confirmPassword,
                          decoration: adminInput('Confirm password'),
                          obscureText: true,
                          validator: (value) => value != _password.text ? 'Passwords do not match' : null,
                        ),
                      ] else ...[
                        DropdownButtonFormField<DriverUserOption>(
                    initialValue: _selectedAccount,
                    decoration: adminInput('Existing driver account'),
                    items: _accounts
                        .map(
                          (account) => DropdownMenuItem(
                            value: account,
                            child: Text(account.username),
                          ),
                        )
                        .toList(),
                    onChanged: _saving
                        ? null
                        : (account) =>
                              setState(() => _selectedAccount = account),
                    validator: (account) =>
                        account == null ? 'Select a driver account' : null,
                        ),
                        if (_accounts.isEmpty)
                          const Padding(
                            padding: EdgeInsets.only(top: 8),
                            child: Text('No existing unlinked Driver accounts. Switch on Create a new login account.'),
                          ),
                      ],
                    ],
                  ),
                ),
                adminSection('Driver information'),
                adminCard(
                  child: Column(
                    children: [
                      TextFormField(
                        controller: _driverCode,
                        decoration: adminInput('Driver code'),
                        textCapitalization: TextCapitalization.characters,
                        validator: (value) =>
                            value == null || value.trim().isEmpty
                            ? 'Driver code is required'
                            : null,
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        controller: _fullName,
                        decoration: adminInput('Full name'),
                        textCapitalization: TextCapitalization.words,
                        validator: (value) =>
                            value == null || value.trim().isEmpty
                            ? 'Full name is required'
                            : null,
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        controller: _licenseNumber,
                        decoration: adminInput('License number'),
                      ),
                      const SizedBox(height: 12),
                      _dateField(
                        label: 'License expiry',
                        value: _dateText(_licenseExpiry),
                        onTap: () => _chooseDate(isExpiry: true),
                        trailing: _licenseExpiry == null
                            ? null
                            : IconButton(
                                tooltip: 'Clear license expiry',
                                onPressed: _saving
                                    ? null
                                    : () =>
                                          setState(() => _licenseExpiry = null),
                                icon: const Icon(Icons.clear),
                              ),
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        controller: _phone,
                        decoration: adminInput('Phone'),
                        keyboardType: TextInputType.phone,
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        controller: _address,
                        decoration: adminInput('Address'),
                        minLines: 2,
                        maxLines: 3,
                      ),
                      const SizedBox(height: 12),
                      _dateField(
                        label: 'Joining date',
                        value: _dateText(_joiningDate),
                        onTap: () => _chooseDate(isExpiry: false),
                      ),
                    ],
                  ),
                ),
                if (_error != null) ...[
                  const SizedBox(height: 8),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 20),
                    child: Text(
                      _error!,
                      style: const TextStyle(color: Colors.red),
                    ),
                  ),
                ],
                Padding(
                  padding: const EdgeInsets.fromLTRB(20, 16, 20, 0),
                  child: FilledButton.icon(
                    onPressed: _saving ? null : _submit,
                    icon: _saving
                        ? const SizedBox(
                            width: 18,
                            height: 18,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : const Icon(Icons.person_add_alt_1),
                    label: Text(_saving ? 'Saving…' : 'Add Driver'),
                  ),
                ),
              ],
            ),
          ),
  );

  Widget _dateField({
    required String label,
    required String value,
    required VoidCallback onTap,
    Widget? trailing,
  }) => InkWell(
    onTap: _saving ? null : onTap,
    child: InputDecorator(
      decoration: adminInput(label, icon: Icons.calendar_today).copyWith(
        suffixIcon: trailing ?? const Icon(Icons.edit_calendar_outlined),
      ),
      child: Text(value),
    ),
  );

}
