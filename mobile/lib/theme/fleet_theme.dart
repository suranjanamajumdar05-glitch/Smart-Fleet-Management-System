import 'package:flutter/material.dart';

abstract final class FleetColors {
  static const navy = Color(0xFF102C46);
  static const teal = Color(0xFF087F8C);
  static const blue = navy;
  static const canvas = Color(0xFFF3F6FA);
  static const surface = Colors.white;
  static const border = Color(0xFFD8E1EA);
  static const muted = Color(0xFF627D98);
  static const green = Color(0xFF23845B);
  static const amber = Color(0xFFB7791F);
  static const red = Color(0xFFB42318);
}

abstract final class FleetMetrics {
  static const pageHorizontal = 18.0;
  static const cardRadius = 20.0;
  static const panelRadius = 24.0;
}

abstract final class FleetTheme {
  static ThemeData get data => ThemeData(
    useMaterial3: true,
    colorScheme: ColorScheme.fromSeed(
      seedColor: FleetColors.teal,
      primary: FleetColors.navy,
      secondary: FleetColors.teal,
      surface: FleetColors.surface,
    ),
    scaffoldBackgroundColor: FleetColors.canvas,
    appBarTheme: const AppBarTheme(
      backgroundColor: FleetColors.canvas,
      foregroundColor: FleetColors.navy,
      centerTitle: false,
      elevation: 0,
      scrolledUnderElevation: 0,
      titleTextStyle: TextStyle(
        fontSize: 20,
        fontWeight: FontWeight.w800,
        color: FleetColors.navy,
      ),
    ),
    cardTheme: CardThemeData(
      color: FleetColors.surface,
      elevation: 1,
      shadowColor: const Color(0x14102C46),
      margin: const EdgeInsets.symmetric(vertical: 6),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(FleetMetrics.cardRadius),
        side: const BorderSide(color: FleetColors.border),
      ),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: FleetColors.surface,
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: const BorderSide(color: FleetColors.border),
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: const BorderSide(color: FleetColors.border),
      ),
      contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 15),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        backgroundColor: FleetColors.teal,
        foregroundColor: Colors.white,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
        textStyle: const TextStyle(fontWeight: FontWeight.w700),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
        side: const BorderSide(color: Color(0xFFCBD7E2)),
        foregroundColor: FleetColors.navy,
      ),
    ),
    snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating),
  );
}
