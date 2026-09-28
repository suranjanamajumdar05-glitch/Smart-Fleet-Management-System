import 'package:camera/camera.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:truck_dashboard/main.dart';

void main() {
  test('SmartFleetApp keeps the selected device camera', () {
    const camera = CameraDescription(
      name: 'test-camera',
      lensDirection: CameraLensDirection.back,
      sensorOrientation: 90,
    );
    const app = SmartFleetApp(camera: camera);

    expect(app.camera, same(camera));
  });
}
