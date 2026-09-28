import 'dart:async';

import 'package:flutter/material.dart';

import '../models/geocoding_result.dart';
import '../services/api_service.dart';

class LocationSearchField extends StatefulWidget {
  final String label;
  final String hint;
  final IconData icon;
  final ValueChanged<GeocodingResult?> onSelected;
  final Future<List<GeocodingResult>> Function(String query)? searchPlaces;

  const LocationSearchField({
    super.key,
    required this.label,
    required this.hint,
    required this.icon,
    required this.onSelected,
    this.searchPlaces,
  });

  @override
  State<LocationSearchField> createState() => _LocationSearchFieldState();
}

class _LocationSearchFieldState extends State<LocationSearchField> {
  final FleetApiService _api = FleetApiService();
  final TextEditingController _controller = TextEditingController();
  Timer? _searchDebounce;
  List<GeocodingResult> _results = const [];
  GeocodingResult? _selected;
  String? _error;
  bool _loading = false;
  int _requestVersion = 0;

  @override
  void dispose() {
    _searchDebounce?.cancel();
    _controller.dispose();
    _api.close();
    super.dispose();
  }

  void _onTextChanged(String _) {
    if (_selected != null) {
      _selected = null;
      widget.onSelected(null);
    }
    _searchDebounce?.cancel();
    _requestVersion++;
    setState(() {
      _results = const [];
      _error = null;
    });
  }

  void _search() {
    final query = _controller.text.trim();
    if (query.length < 2) {
      setState(() => _error = 'Enter at least two characters to search.');
      return;
    }
    _searchDebounce?.cancel();
    final version = ++_requestVersion;
    setState(() {
      _loading = true;
      _error = null;
      _results = const [];
    });
    // Search is explicitly started by the user; this short debounce combines
    // rapid taps. The backend also applies a shared one-request-per-second cap.
    _searchDebounce = Timer(const Duration(milliseconds: 350), () async {
      try {
        final results =
            await (widget.searchPlaces?.call(query) ??
                _api.searchLocations(query));
        if (!mounted || version != _requestVersion) return;
        setState(() {
          _results = results;
          _loading = false;
          if (results.isEmpty) {
            _error =
                'No matching locations. Try adding a locality or postcode.';
          }
        });
      } catch (error) {
        if (!mounted || version != _requestVersion) return;
        setState(() {
          _loading = false;
          _error = error.toString();
        });
      }
    });
  }

  void _select(GeocodingResult result) {
    _searchDebounce?.cancel();
    setState(() {
      _selected = result;
      _controller.text = result.displayName;
      _results = const [];
      _error = null;
    });
    widget.onSelected(result);
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        TextField(
          controller: _controller,
          onChanged: _onTextChanged,
          textInputAction: TextInputAction.search,
          onSubmitted: (_) => _search(),
          decoration: InputDecoration(
            labelText: widget.label,
            hintText: widget.hint,
            prefixIcon: Icon(widget.icon),
            suffixIcon: IconButton(
              tooltip: 'Search places',
              onPressed: _loading ? null : _search,
              icon: _loading
                  ? const SizedBox(
                      width: 20,
                      height: 20,
                      child: CircularProgressIndicator(strokeWidth: 2),
                    )
                  : const Icon(Icons.search),
            ),
          ),
        ),
        if (_selected != null) ...[
          const SizedBox(height: 8),
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: colors.primaryContainer.withValues(alpha: 0.55),
              borderRadius: BorderRadius.circular(14),
            ),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Icon(Icons.check_circle, color: colors.primary),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        _selected!.name,
                        style: const TextStyle(fontWeight: FontWeight.w700),
                      ),
                      Text(
                        _selected!.displayName,
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                      ),
                      if (_selected!.postcode.isNotEmpty)
                        Text(
                          'Postcode ${_selected!.postcode}',
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ],
        if (_error != null) ...[
          const SizedBox(height: 6),
          Text(_error!, style: TextStyle(color: colors.error)),
        ],
        if (_results.isNotEmpty) ...[
          const SizedBox(height: 8),
          Material(
            color: colors.surface,
            clipBehavior: Clip.antiAlias,
            shape: RoundedRectangleBorder(
              side: BorderSide(color: colors.outlineVariant),
              borderRadius: BorderRadius.circular(14),
            ),
            child: ListView.separated(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              itemCount: _results.length,
              separatorBuilder: (_, _) =>
                  Divider(height: 1, color: colors.outlineVariant),
              itemBuilder: (context, index) {
                final result = _results[index];
                final details = [
                  if (result.locality.isNotEmpty) result.locality,
                  if (result.postcode.isNotEmpty) result.postcode,
                ].join(' · ');
                return ListTile(
                  leading: const Icon(Icons.place_outlined),
                  title: Text(
                    result.name,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                  subtitle: Text(
                    details.isEmpty
                        ? result.displayName
                        : '$details\n${result.displayName}',
                    maxLines: 3,
                    overflow: TextOverflow.ellipsis,
                  ),
                  isThreeLine: true,
                  onTap: () => _select(result),
                );
              },
            ),
          ),
        ],
      ],
    );
  }
}
