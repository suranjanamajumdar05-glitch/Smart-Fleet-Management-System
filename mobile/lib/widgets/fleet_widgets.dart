import 'package:flutter/material.dart';

import '../theme/fleet_theme.dart';

class FleetHeroPanel extends StatelessWidget {
  const FleetHeroPanel({
    super.key,
    required this.eyebrow,
    required this.title,
    this.subtitle,
    this.footer,
  });

  final String eyebrow;
  final String title;
  final String? subtitle;
  final Widget? footer;

  @override
  Widget build(BuildContext context) => Container(
    width: double.infinity,
    padding: const EdgeInsets.all(22),
    decoration: BoxDecoration(
      borderRadius: BorderRadius.circular(FleetMetrics.panelRadius),
      gradient: const LinearGradient(
        colors: [FleetColors.navy, FleetColors.teal],
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
      ),
    ),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          eyebrow.toUpperCase(),
          style: const TextStyle(
            color: Colors.white70,
            letterSpacing: 1.2,
            fontSize: 12,
            fontWeight: FontWeight.w700,
          ),
        ),
        const SizedBox(height: 10),
        Text(
          title,
          style: Theme.of(context).textTheme.headlineSmall
              ?.copyWith(color: Colors.white, fontWeight: FontWeight.w800),
        ),
        if (subtitle != null) ...[
          const SizedBox(height: 6),
          Text(
            subtitle!,
            style: const TextStyle(color: Colors.white70, height: 1.35),
          ),
        ],
        if (footer != null) ...[const SizedBox(height: 16), footer!],
      ],
    ),
  );
}

class FleetHeroChip extends StatelessWidget {
  const FleetHeroChip({super.key, required this.icon, required this.label});

  final IconData icon;
  final String label;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 7),
    decoration: BoxDecoration(
      color: Colors.white.withValues(alpha: .14),
      borderRadius: BorderRadius.circular(20),
    ),
    child: Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon, color: Colors.white, size: 16),
        const SizedBox(width: 6),
        Text(
          label,
          style: const TextStyle(
            color: Colors.white,
            fontWeight: FontWeight.w600,
          ),
        ),
      ],
    ),
  );
}

class FleetMetricTile extends StatelessWidget {
  const FleetMetricTile({
    super.key,
    required this.icon,
    required this.label,
    required this.value,
    this.compact = false,
  });

  final IconData icon;
  final String label;
  final String value;
  final bool compact;

  @override
  Widget build(BuildContext context) => Card(
    margin: EdgeInsets.zero,
    child: Padding(
      padding: EdgeInsets.all(compact ? 14 : 12),
      child: Column(
        crossAxisAlignment: compact
            ? CrossAxisAlignment.start
            : CrossAxisAlignment.center,
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Icon(icon, color: FleetColors.teal),
          const SizedBox(height: 8),
          if (compact)
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                color: FleetColors.navy,
                fontSize: 14,
                fontWeight: FontWeight.w800,
              ),
            ),
          if (compact) const SizedBox(height: 3),
          Text(
            value,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            textAlign: compact ? TextAlign.start : TextAlign.center,
            style: TextStyle(
              color: compact ? FleetColors.muted : FleetColors.navy,
              fontSize: compact ? 12 : 20,
              height: 1.2,
              fontWeight: compact ? FontWeight.w500 : FontWeight.w800,
            ),
          ),
          if (!compact) ...[
            const SizedBox(height: 4),
            Text(
              label,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              textAlign: TextAlign.center,
              style: const TextStyle(
                color: FleetColors.muted,
                fontSize: 12,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
        ],
      ),
    ),
  );
}

class FleetSectionHeader extends StatelessWidget {
  const FleetSectionHeader({super.key, required this.title, this.trailing});

  final String title;
  final Widget? trailing;

  @override
  Widget build(BuildContext context) => Row(
    children: [
      Expanded(
        child: Text(
          title,
          style: Theme.of(context).textTheme.titleMedium
              ?.copyWith(color: FleetColors.navy, fontWeight: FontWeight.w800),
        ),
      ),
      ?trailing,
    ],
  );
}
