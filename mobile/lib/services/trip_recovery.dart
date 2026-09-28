Map<String, dynamic>? mostRecentUnfinishedTrip(
  Iterable<Map<String, dynamic>> trips,
) {
  final unfinished =
      trips.where((trip) {
        final status = trip['status']?.toString().toUpperCase();
        return status == 'AWAITING_START_EVIDENCE' ||
            status == 'ONGOING' ||
            status == 'AWAITING_END_EVIDENCE';
      }).toList()..sort(
        (a, b) => (b['startTime']?.toString() ?? '').compareTo(
          a['startTime']?.toString() ?? '',
        ),
      );
  return unfinished.isEmpty ? null : unfinished.first;
}
