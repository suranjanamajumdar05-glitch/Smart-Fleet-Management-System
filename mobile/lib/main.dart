import 'package:camera/camera.dart';
import 'package:flutter/material.dart';
import 'screens/login_screen.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final cameras = await availableCameras();
  final firstCamera = cameras.first;

  runApp(
    SmartFleetApp(camera: firstCamera),
  );
}

class SmartFleetApp extends StatelessWidget {
  final CameraDescription camera;

  const SmartFleetApp({
    super.key,
    required this.camera,
  });

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      title: 'Smart Fleet System',
      home: LoginScreen(camera: camera),
    );
  }
}