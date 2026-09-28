export '../../theme/fleet_theme.dart' show FleetColors;

class FleetVehicle {
  FleetVehicle({
    this.id,
    required this.registration,
    required this.code,
    this.qrId = '',
    this.manufacturer,
    this.model,
    this.manufactureYear,
    this.fuelType,
    this.fuelTankCapacity,
    this.manufacturerMileage,
    this.ownerExpectedMileage,
    this.status,
    this.createdAt,
  });

  final int? id;
  String registration;
  String code;
  String qrId;
  final String? manufacturer;
  final String? model;
  final int? manufactureYear;
  final String? fuelType;
  final double? fuelTankCapacity;
  final double? manufacturerMileage;
  final double? ownerExpectedMileage;
  String? status;
  final String? createdAt;

  factory FleetVehicle.fromJson(Map<String, dynamic> json) => FleetVehicle(
    id: (json['vehicleId'] as num?)?.toInt(),
    registration: json['registrationNumber']?.toString() ?? '',
    code: json['vehicleCode']?.toString() ?? '',
    manufacturer: json['manufacturer']?.toString(),
    model: json['model']?.toString(),
    manufactureYear: (json['manufactureYear'] as num?)?.toInt(),
    fuelType: json['fuelType']?.toString(),
    fuelTankCapacity: (json['fuelTankCapacity'] as num?)?.toDouble(),
    manufacturerMileage: (json['manufacturerMileage'] as num?)?.toDouble(),
    ownerExpectedMileage: (json['ownerExpectedMileage'] as num?)?.toDouble(),
    status: json['status']?.toString(),
    createdAt: json['createdAt']?.toString(),
  );

  FleetVehicle withQrId(String value) => FleetVehicle(
    id: id,
    registration: registration,
    code: code,
    qrId: value,
    manufacturer: manufacturer,
    model: model,
    manufactureYear: manufactureYear,
    fuelType: fuelType,
    fuelTankCapacity: fuelTankCapacity,
    manufacturerMileage: manufacturerMileage,
    ownerExpectedMileage: ownerExpectedMileage,
    status: status,
    createdAt: createdAt,
  );

  Map<String, dynamic> toJson() => {
    'vehicleCode': code,
    'registrationNumber': registration,
    'manufacturer': manufacturer,
    'model': model,
    'manufactureYear': manufactureYear,
    'fuelType': fuelType,
    'fuelTankCapacity': fuelTankCapacity,
    'manufacturerMileage': manufacturerMileage,
    'ownerExpectedMileage': ownerExpectedMileage,
    'status': status,
    'createdAt': createdAt,
  };
}

class FleetDriver {
  const FleetDriver({
    required this.id,
    required this.name,
    required this.username,
    this.driverCode = '',
    this.phone = '',
    this.status = '',
  });

  final int id;
  final String name;
  final String username;
  final String driverCode;
  final String phone;
  final String status;

  factory FleetDriver.fromJson(Map<String, dynamic> json) {
    final user = json['user'];
    final username = user is Map<String, dynamic>
        ? user['username']?.toString() ?? ''
        : json['username']?.toString() ?? '';
    return FleetDriver(
      id: (json['driverId'] as num?)?.toInt() ?? 0,
      name: json['fullName']?.toString() ?? '',
      username: username,
      driverCode: json['driverCode']?.toString() ?? '',
      phone: json['phone']?.toString() ?? '',
      status: json['status']?.toString() ?? '',
    );
  }
}

class DriverUserOption {
  const DriverUserOption({required this.id, required this.username});

  final int id;
  final String username;

  factory DriverUserOption.fromJson(Map<String, dynamic> json) =>
      DriverUserOption(
        id: (json['userId'] as num?)?.toInt() ?? 0,
        username: json['username']?.toString() ?? '',
      );
}

class FleetTrip {
  const FleetTrip({
    required this.id,
    required this.status,
    this.startedAt,
    this.endedAt,
    this.origin,
    this.destination,
    this.assignmentId,
    this.driverCode = '',
    this.driverName = '',
    this.vehicleCode = '',
    this.registrationNumber = '',
  });

  final int id;
  final String status;
  final String? startedAt;
  final String? endedAt;
  final String? origin;
  final String? destination;
  final int? assignmentId;
  final String driverCode;
  final String driverName;
  final String vehicleCode;
  final String registrationNumber;

  factory FleetTrip.fromJson(Map<String, dynamic> json) => FleetTrip(
    id: (json['tripId'] as num?)?.toInt() ?? 0,
    status: json['status']?.toString() ?? '',
    startedAt: json['startTime']?.toString(),
    endedAt: json['endTime']?.toString(),
    origin: json['origin']?.toString(),
    destination: json['destination']?.toString(),
    assignmentId: (json['assignmentId'] as num?)?.toInt(),
    driverCode: json['driverCode']?.toString() ?? '',
    driverName: json['driverName']?.toString() ?? '',
    vehicleCode: json['vehicleCode']?.toString() ?? '',
    registrationNumber: json['registrationNumber']?.toString() ?? '',
  );
}

class AdminEvidenceRecord {
  const AdminEvidenceRecord({
    required this.id,
    required this.tripId,
    required this.type,
    required this.evidenceStatus,
    required this.analysisStatus,
    required this.driverName,
    required this.vehicleCode,
    required this.registrationNumber,
    required this.fileUrl,
    this.odometerReading,
    this.fuelLevel,
    this.capturedAt,
    this.uploadedAt,
  });

  final int id;
  final int tripId;
  final String type;
  final String evidenceStatus;
  final String analysisStatus;
  final String driverName;
  final String vehicleCode;
  final String registrationNumber;
  final String fileUrl;
  final String? odometerReading;
  final String? fuelLevel;
  final String? capturedAt;
  final String? uploadedAt;

  factory AdminEvidenceRecord.fromJson(Map<String, dynamic> json) =>
      AdminEvidenceRecord(
        id: (json['evidenceId'] as num?)?.toInt() ?? 0,
        tripId: (json['tripId'] as num?)?.toInt() ?? 0,
        type: json['evidenceType']?.toString() ?? '',
        evidenceStatus: json['evidenceStatus']?.toString() ?? 'UNKNOWN',
        analysisStatus: json['analysisStatus']?.toString() ?? 'PENDING',
        driverName: json['driverName']?.toString() ?? 'Driver',
        vehicleCode: json['vehicleCode']?.toString() ?? '',
        registrationNumber: json['registrationNumber']?.toString() ?? '',
        fileUrl: json['fileUrl']?.toString() ?? '',
        odometerReading: json['odometerReading']?.toString(),
        fuelLevel: json['fuelLevel']?.toString(),
        capturedAt: json['capturedAt']?.toString(),
        uploadedAt: json['uploadedAt']?.toString(),
      );
}

class FuelAnomalyRecord {
  const FuelAnomalyRecord({
    required this.id,
    required this.tripId,
    required this.status,
    required this.driverName,
    required this.driverCode,
    required this.vehicleCode,
    required this.registrationNumber,
    this.createdAt,
    this.distanceKm,
    this.fuelConsumedLiters,
    this.expectedFuelLiters,
    this.expectedMileage,
    this.observedMileage,
    this.excessFuelLiters,
    this.deviationPercentage,
  });

  final int id;
  final int tripId;
  final String status;
  final String driverName;
  final String driverCode;
  final String vehicleCode;
  final String registrationNumber;
  final String? createdAt;
  final double? distanceKm;
  final double? fuelConsumedLiters;
  final double? expectedFuelLiters;
  final double? expectedMileage;
  final double? observedMileage;
  final double? excessFuelLiters;
  final double? deviationPercentage;

  factory FuelAnomalyRecord.fromJson(Map<String, dynamic> json) =>
      FuelAnomalyRecord(
        id: (json['anomalyId'] as num?)?.toInt() ?? 0,
        tripId: (json['tripId'] as num?)?.toInt() ?? 0,
        status: json['status']?.toString() ?? 'OPEN',
        driverName: json['driverName']?.toString() ?? 'Driver',
        driverCode: json['driverCode']?.toString() ?? '',
        vehicleCode: json['vehicleCode']?.toString() ?? '',
        registrationNumber: json['registrationNumber']?.toString() ?? '',
        createdAt: json['createdAt']?.toString(),
        distanceKm: (json['distanceKm'] as num?)?.toDouble(),
        fuelConsumedLiters: (json['fuelConsumedLiters'] as num?)?.toDouble(),
        expectedFuelLiters: (json['expectedFuelLiters'] as num?)?.toDouble(),
        expectedMileage: (json['expectedMileageKmPerLiter'] as num?)?.toDouble(),
        observedMileage: (json['observedMileageKmPerLiter'] as num?)?.toDouble(),
        excessFuelLiters: (json['excessFuelLiters'] as num?)?.toDouble(),
        deviationPercentage: (json['deviationPercentage'] as num?)?.toDouble(),
      );
}

class AdminAlertRecord {
  const AdminAlertRecord({
    required this.id,
    required this.type,
    required this.title,
    required this.message,
    required this.tripId,
    required this.driverName,
    required this.vehicleCode,
    required this.registrationNumber,
    this.occurredAt,
  });

  final String id;
  final String type;
  final String title;
  final String message;
  final int tripId;
  final String driverName;
  final String vehicleCode;
  final String registrationNumber;
  final String? occurredAt;

  factory AdminAlertRecord.fromJson(Map<String, dynamic> json) =>
      AdminAlertRecord(
        id: json['id']?.toString() ?? '',
        type: json['type']?.toString() ?? '',
        title: json['title']?.toString() ?? 'Fleet notification',
        message: json['message']?.toString() ?? '',
        tripId: (json['tripId'] as num?)?.toInt() ?? 0,
        driverName: json['driverName']?.toString() ?? 'Driver',
        vehicleCode: json['vehicleCode']?.toString() ?? '',
        registrationNumber: json['registrationNumber']?.toString() ?? '',
        occurredAt: json['occurredAt']?.toString(),
      );
}

class FleetQrCode {
  const FleetQrCode({
    required this.qrId,
    required this.qrIdentifier,
    required this.vehicleId,
  });

  final int? qrId;
  final String qrIdentifier;
  final int? vehicleId;

  factory FleetQrCode.fromJson(Map<String, dynamic> json) {
    final vehicle = json['vehicle'];
    final vehicleId = vehicle is Map<String, dynamic>
        ? vehicle['vehicleId']
        : json['vehicleId'];
    return FleetQrCode(
      qrId: (json['qrId'] as num?)?.toInt(),
      qrIdentifier: json['qrIdentifier']?.toString() ?? '',
      vehicleId: (vehicleId as num?)?.toInt(),
    );
  }
}

class AdminDashboardMetrics {
  const AdminDashboardMetrics({
    required this.totalVehicles,
    required this.activeVehicles,
    required this.inactiveVehicles,
    required this.totalDrivers,
  });

  final int totalVehicles;
  final int activeVehicles;
  final int inactiveVehicles;
  final int totalDrivers;

  factory AdminDashboardMetrics.fromJson(Map<String, dynamic> json) =>
      AdminDashboardMetrics(
        totalVehicles: (json['totalVehicles'] as num?)?.toInt() ?? 0,
        activeVehicles: (json['activeVehicles'] as num?)?.toInt() ?? 0,
        inactiveVehicles: (json['inactiveVehicles'] as num?)?.toInt() ?? 0,
        totalDrivers: (json['totalDrivers'] as num?)?.toInt() ?? 0,
      );
}

enum CarDocumentType {
  roadworthiness('ROADWORTHINESS', 'Roadworthiness'),
  insurance('INSURANCE', 'Insurance'),
  registrationCertificate(
    'REGISTRATION_CERTIFICATE',
    'Registration Certificate',
  ),
  fitnessCertificate('FITNESS_CERTIFICATE', 'Fitness Certificate'),
  commercialInsurance('COMMERCIAL_INSURANCE', 'Commercial Insurance'),
  pucCertificate('PUC_CERTIFICATE', 'PUC Certificate'),
  permitCertificate('PERMIT_CERTIFICATE', 'Permit Certificate');

  const CarDocumentType(this.code, this.label);

  final String code;
  final String label;
}

class CarDocumentMetadata {
  const CarDocumentMetadata({
    required this.vehicleId,
    required this.type,
    required this.uploaded,
    this.documentId,
    this.originalFilename,
    this.fileSizeBytes,
    this.uploadedAt,
    this.contentUrl,
  });

  final int vehicleId;
  final CarDocumentType type;
  final bool uploaded;
  final int? documentId;
  final String? originalFilename;
  final int? fileSizeBytes;
  final String? uploadedAt;
  final String? contentUrl;

  factory CarDocumentMetadata.fromJson(Map<String, dynamic> json) {
    final code = json['documentType']?.toString();
    final type = CarDocumentType.values.firstWhere((item) => item.code == code);
    return CarDocumentMetadata(
      vehicleId: (json['vehicleId'] as num).toInt(),
      type: type,
      uploaded: json['uploaded'] == true,
      documentId: (json['documentId'] as num?)?.toInt(),
      originalFilename: json['originalFilename']?.toString(),
      fileSizeBytes: (json['fileSizeBytes'] as num?)?.toInt(),
      uploadedAt: json['uploadedAt']?.toString(),
      contentUrl: json['contentUrl']?.toString(),
    );
  }
}
