import 'package:flutter/material.dart';

import '../../theme/fleet_theme.dart';
import '../../widgets/fleet_widgets.dart';

AppBar adminAppBar(String title, {List<Widget> actions = const []}) => AppBar(
  title: Text(
    title,
    style: const TextStyle(
      fontWeight: FontWeight.w700,
      color: FleetColors.navy,
    ),
  ),
  actions: actions,
);

Widget adminSection(String title, {Widget? trailing}) => Padding(
  padding: const EdgeInsets.fromLTRB(20, 20, 20, 10),
  child: FleetSectionHeader(title: title, trailing: trailing),
);

Widget adminCard({
  required Widget child,
  EdgeInsets padding = const EdgeInsets.all(16),
}) => Card(
  margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
  elevation: 1,
  shape: RoundedRectangleBorder(
    borderRadius: BorderRadius.circular(FleetMetrics.cardRadius),
    side: const BorderSide(color: FleetColors.border),
  ),
  child: Padding(padding: padding, child: child),
);

Widget adminStatus(String text, {bool good = true}) {
  final color = good ? FleetColors.green : FleetColors.amber;
  return Container(
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
    decoration: BoxDecoration(
      color: color.withValues(alpha: .10),
      borderRadius: BorderRadius.circular(20),
    ),
    child: Text(
      text,
      style: TextStyle(color: color, fontSize: 12, fontWeight: FontWeight.w700),
    ),
  );
}

Widget adminInfo(String label, String value, {IconData? icon}) => Padding(
  padding: const EdgeInsets.symmetric(vertical: 6),
  child: Row(
    children: [
      if (icon != null) ...[
        Icon(icon, size: 17, color: FleetColors.muted),
        const SizedBox(width: 8),
      ],
      Expanded(
        child: Text(
          label,
          style: const TextStyle(color: FleetColors.muted, fontSize: 13),
        ),
      ),
      Text(
        value,
        style: const TextStyle(
          color: FleetColors.navy,
          fontWeight: FontWeight.w600,
        ),
      ),
    ],
  ),
);

InputDecoration adminInput(String label, {String? suffix, IconData? icon}) =>
    InputDecoration(
      labelText: label,
      suffixText: suffix,
      prefixIcon: icon == null ? null : Icon(icon),
      filled: true,
      fillColor: Colors.white,
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: const BorderSide(color: FleetColors.border),
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: const BorderSide(color: FleetColors.border),
      ),
    );

Widget adminEmpty(String message) => Padding(
  padding: const EdgeInsets.all(32),
  child: Center(
    child: Text(
      message,
      textAlign: TextAlign.center,
      style: const TextStyle(color: FleetColors.muted),
    ),
  ),
);
