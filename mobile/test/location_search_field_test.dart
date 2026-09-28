import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:truck_dashboard/models/geocoding_result.dart';
import 'package:truck_dashboard/widgets/location_search_field.dart';

void main() {
  testWidgets(
    'place search is user-submitted and selecting a match returns its coordinates',
    (tester) async {
      var calls = 0;
      GeocodingResult? selected;
      await tester.pumpWidget(
        MaterialApp(
          home: Scaffold(
            body: LocationSearchField(
              label: 'Destination',
              hint: 'Address or place',
              icon: Icons.flag_outlined,
              onSelected: (place) => selected = place,
              searchPlaces: (query) async {
                calls++;
                expect(query, 'South City Kolkata');
                return const [
                  GeocodingResult(
                    name: 'South City Mall',
                    displayName: 'South City Mall, Kolkata, West Bengal, India',
                    locality: 'Kolkata',
                    postcode: '700068',
                    latitude: 22.5011,
                    longitude: 88.3616,
                  ),
                ];
              },
            ),
          ),
        ),
      );

      await tester.enterText(find.byType(TextField), 'South City Kolkata');
      await tester.pump();
      expect(
        calls,
        0,
        reason: 'Typing must not trigger client-side autocomplete.',
      );
      await tester.tap(find.byTooltip('Search places'));
      await tester.pump(const Duration(milliseconds: 400));
      await tester.pumpAndSettle();

      expect(calls, 1);
      expect(find.text('South City Mall'), findsOneWidget);
      await tester.tap(find.text('South City Mall'));
      await tester.pump();

      expect(selected?.latitude, 22.5011);
      expect(selected?.longitude, 88.3616);
      expect(selected?.postcode, '700068');
    },
  );
}
