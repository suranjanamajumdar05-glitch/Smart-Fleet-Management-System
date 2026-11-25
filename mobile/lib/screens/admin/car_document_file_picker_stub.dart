import 'package:url_launcher/url_launcher.dart';

Future<void> openAdminPdf(
  String url, {
  required Map<String, String> headers,
}) async {
  final opened = await launchUrl(
    Uri.parse(url),
    mode: LaunchMode.externalApplication,
  );
  if (!opened) {
    throw Exception('Could not open the vehicle document.');
  }
}
