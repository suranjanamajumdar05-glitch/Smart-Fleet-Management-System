import 'dart:html' as html;

import 'package:http/http.dart' as http;

Future<void> openAdminPdf(
  String url, {
  required Map<String, String> headers,
}) async {
  // Open synchronously during the click gesture so popup blockers allow it.
  final viewer = html.window.open('about:blank', '_blank');
  if (viewer == null) {
    throw Exception('Allow pop-ups for this app to view vehicle documents.');
  }

  try {
    final response = await http
        .get(Uri.parse(url), headers: headers)
        .timeout(const Duration(seconds: 30));
    if (response.statusCode < 200 || response.statusCode >= 300) {
      final message = switch (response.statusCode) {
        401 => 'Your session has expired. Sign in again to view this document.',
        403 => 'Your account is not allowed to view this vehicle document.',
        404 => 'This vehicle document could not be found.',
        _ =>
          'Could not load the vehicle document (HTTP ${response.statusCode}).',
      };
      throw Exception(message);
    }
    if (response.bodyBytes.isEmpty) {
      throw Exception('The vehicle document is empty.');
    }

    final blob = html.Blob([response.bodyBytes], 'application/pdf');
    final objectUrl = html.Url.createObjectUrlFromBlob(blob);
    viewer.location.href = objectUrl;
  } catch (_) {
    viewer.close();
    rethrow;
  }
}
