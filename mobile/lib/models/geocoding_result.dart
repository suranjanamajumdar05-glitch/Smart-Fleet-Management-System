class GeocodingResult {
  final String name;
  final String displayName;
  final String locality;
  final String postcode;
  final double latitude;
  final double longitude;

  const GeocodingResult({
    required this.name,
    required this.displayName,
    required this.locality,
    required this.postcode,
    required this.latitude,
    required this.longitude,
  });

  factory GeocodingResult.fromJson(Map<String, dynamic> json) {
    final latitude = json['latitude'];
    final longitude = json['longitude'];
    if (latitude is! num || longitude is! num) {
      throw const FormatException('Location coordinates are missing.');
    }
    return GeocodingResult(
      name: json['name']?.toString() ?? '',
      displayName: json['displayName']?.toString() ?? '',
      locality: json['locality']?.toString() ?? '',
      postcode: json['postcode']?.toString() ?? '',
      latitude: latitude.toDouble(),
      longitude: longitude.toDouble(),
    );
  }
}
