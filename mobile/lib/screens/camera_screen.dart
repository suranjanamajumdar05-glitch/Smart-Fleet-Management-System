import 'dart:io';

import 'package:camera/camera.dart';
import 'package:flutter/material.dart';

class CameraScreen extends StatefulWidget {
  const CameraScreen({
    super.key,
    required this.camera,
  });

  final CameraDescription camera;

  @override
  State<CameraScreen> createState() => _CameraScreenState();
}

class _CameraScreenState extends State<CameraScreen> {
  late CameraController _controller;
  late Future<void> _initializeControllerFuture;

  String? capturedImagePath;

  @override
  void initState() {
    super.initState();

    _controller = CameraController(
      widget.camera,
      ResolutionPreset.medium,
      enableAudio: false,
    );

    _initializeControllerFuture = _controller.initialize();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  Future<void> takePhoto() async {
    try {
      await _initializeControllerFuture;

      final XFile image = await _controller.takePicture();

      if (!mounted) return;

      setState(() {
        capturedImagePath = image.path;
      });
    } catch (e) {
      if (!mounted) return;

      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text('Could not take photo: $e'),
        ),
      );
    }
  }

  void retakePhoto() {
    setState(() {
      capturedImagePath = null;
    });
  }

  void usePhoto() {
    if (capturedImagePath == null) return;

    Navigator.pop(context, capturedImagePath);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(
          capturedImagePath == null
              ? 'Take Odometer Photo'
              : 'Check Photo',
        ),
      ),

      body: capturedImagePath == null
          ? FutureBuilder<void>(
              future: _initializeControllerFuture,
              builder: (context, snapshot) {
                if (snapshot.connectionState == ConnectionState.done) {
                  return Stack(
                    children: [
                      // Camera preview
                      CameraPreview(_controller),

                      // QR + Odometer guide
                      SafeArea(
                        child: Center(
                          child: Column(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Container(
                                width: 300,
                                height: 220,
                                decoration: BoxDecoration(
                                  border: Border.all(
                                    color: Colors.white,
                                    width: 3,
                                  ),
                                  borderRadius: BorderRadius.circular(15),
                                ),
                              ),

                              const SizedBox(height: 15),

                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 16,
                                  vertical: 8,
                                ),
                                decoration: BoxDecoration(
                                  color: Colors.black54,
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                child: const Text(
                                  'Keep QR + odometer visible',
                                  style: TextStyle(
                                    color: Colors.white,
                                    fontSize: 16,
                                    fontWeight: FontWeight.bold,
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  );
                }

                return const Center(
                  child: CircularProgressIndicator(),
                );
              },
            )
          : Column(
              children: [
                Expanded(
                  child: Image.file(
                    File(capturedImagePath!),
                    width: double.infinity,
                    fit: BoxFit.contain,
                  ),
                ),

                SafeArea(
                  top: false,
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(
                      16,
                      10,
                      16,
                      10,
                    ),
                    child: Row(
                      children: [
                        Expanded(
                          child: ElevatedButton(
                            onPressed: retakePhoto,
                            child: const Text('Retake'),
                          ),
                        ),

                        const SizedBox(width: 16),

                        Expanded(
                          child: ElevatedButton(
                            onPressed: usePhoto,
                            child: const Text('Use Photo'),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ],
            ),

      floatingActionButton: capturedImagePath == null
          ? FloatingActionButton(
              onPressed: takePhoto,
              child: const Icon(Icons.camera_alt),
            )
          : null,
    );
  }
}