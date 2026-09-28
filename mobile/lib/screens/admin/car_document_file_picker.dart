import 'car_document_file_picker_stub.dart'
    if (dart.library.html) 'car_document_file_picker_web.dart'
    as platform;

Future<void> openAdminPdf(String url, {required Map<String, String> headers}) =>
    platform.openAdminPdf(url, headers: headers);
