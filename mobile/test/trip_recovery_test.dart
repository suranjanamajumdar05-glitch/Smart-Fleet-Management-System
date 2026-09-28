import 'package:flutter_test/flutter_test.dart';
import 'package:truck_dashboard/services/trip_recovery.dart';

void main() {
  test('restores the newest unfinished trip and ignores completed trips', () {
    final restored = mostRecentUnfinishedTrip([
      {'tripId': 1, 'status': 'COMPLETED', 'startTime': '2026-09-25T10:00:00'},
      {'tripId': 2, 'status': 'ONGOING', 'startTime': '2026-09-25T08:00:00'},
      {'tripId': 4, 'status': 'AWAITING_START_EVIDENCE', 'startTime': '2026-09-25T09:30:00'},
      {
        'tripId': 3,
        'status': 'AWAITING_END_EVIDENCE',
        'startTime': '2026-09-25T09:00:00',
      },
    ]);

    expect(restored?['tripId'], 4);
  });

  test(
    'does not restore an old tracking screen when only completed trips exist',
    () {
      final restored = mostRecentUnfinishedTrip([
        {
          'tripId': 7,
          'status': 'COMPLETED',
          'startTime': '2026-09-25T10:00:00',
        },
      ]);

      expect(restored, isNull);
    },
  );

  test('restores an active trip even if it is the only backend result', () {
    final restored = mostRecentUnfinishedTrip([
      {'tripId': 8, 'status': 'ONGOING', 'startTime': '2026-09-25T10:00:00'},
    ]);

    expect(restored?['tripId'], 8);
  });
}
