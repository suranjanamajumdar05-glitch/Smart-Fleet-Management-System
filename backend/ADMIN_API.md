# Phase 1 Admin API

The API uses the existing raw entity JSON style. Vehicle responses retain the existing `Vehicle` field names; QR responses retain the existing `VehicleQrCode` shape, including its nested `vehicle`.

## Dashboard

| Method and URL | Purpose | Parameters/body | Response | Status/error behavior |
|---|---|---|---|---|
| `GET /api/admin/dashboard` | Return counts available in the shared database | None | JSON object with `totalVehicles`, `activeVehicles`, `inactiveVehicles`, and `totalDrivers` numeric fields; values are calculated at request time | `200`; repository/database failures use Spring's normal error handling |

## Vehicles

| Method and URL | Purpose | Parameters/body | Response | Status/error behavior |
|---|---|---|---|---|
| `GET /api/vehicles` | List shared vehicles | None | JSON array of existing `Vehicle` objects | `200` |
| `GET /api/vehicles/{id}` | Get one vehicle | Path `id` | Existing `Vehicle` object | `200`; `404` when absent |
| `POST /api/vehicles` | Add a shared vehicle | JSON `Vehicle`; `vehicleCode` and `registrationNumber` required by the entity; other existing fields optional | Saved `Vehicle` object | `200` (existing controller convention); `409` for duplicate code or registration; database uniqueness constraints remain authoritative for concurrent requests |
| `PUT /api/vehicles/{id}` | Replace editable vehicle fields | Path `id`; JSON `Vehicle` | Updated `Vehicle` object | `200`; `404` when absent; `409` for duplicate code or registration |
| `PATCH /api/vehicles/{id}/status?status=ACTIVE` | Activate/deactivate a shared vehicle | Path `id`; query `status` must be `ACTIVE` or `INACTIVE` (case-insensitive) | Updated `Vehicle` object | `200`; `400` for invalid status; `404` when absent |
| `DELETE /api/vehicles/{id}` | Delete a shared vehicle (pre-existing operation) | Path `id` | Empty response | Existing controller behavior; no new deletion semantics |

## Vehicle QR

| Method and URL | Purpose | Parameters/body | Response | Status/error behavior |
|---|---|---|---|---|
| `GET /api/vehicle-qr` | List QR codes | None | JSON array of existing `VehicleQrCode` objects | `200` |
| `POST /api/vehicle-qr?vehicleId={id}&qrIdentifier={value}` | Create a QR mapping | Query parameters `vehicleId`, `qrIdentifier` | Saved `VehicleQrCode` object | Existing `200` convention; `404` for missing vehicle; `409` if the vehicle already has a QR or identifier is taken |
| `GET /api/vehicle-qr/scan?qrIdentifier={value}` | Resolve scanned QR (existing Driver-facing contract) | Query `qrIdentifier` | Existing `VehicleQrCode` object with nested vehicle | `200`; `404` when no mapping exists |

QR and vehicle entities keep their existing database tables and uniqueness constraints. Startup initialization adds or reconciles only the ten specified vehicle/code/QR mappings and leaves unrelated records intact.

## Vehicle Documents

The Flutter Admin Vehicle Documents section uses the existing vehicle list and the vehicle's `vehicleId` (`BIGINT`/Java `Long`) for every document request. The API is not Admin-restricted; authentication and authorization are outside this phase.

| Method and URL | Request | Response | Errors |
|---|---|---|---|
| `GET /api/vehicles` | None | Existing vehicle JSON array, including `vehicleId`, `vehicleCode`, and `registrationNumber` | `200`; existing vehicle API errors |
| `GET /api/vehicles/{vehicleId}/documents` | Path `vehicleId` | JSON array with all seven document types in display order. Each item contains `documentId`, `vehicleId`, `documentType`, `displayName`, `uploaded`, `originalFilename`, `fileSizeBytes`, `uploadedAt`, and `contentUrl`. Missing documents have `uploaded: false` and null metadata. | `404` for a missing vehicle; `503` if the migration is not applied |
| `PUT /api/vehicles/{vehicleId}/documents/{documentType}` | `multipart/form-data`, field `file`, PDF up to 10 MiB; document type is one of `ROADWORTHINESS`, `INSURANCE`, `REGISTRATION_CERTIFICATE`, `FITNESS_CERTIFICATE`, `COMMERCIAL_INSURANCE`, `PUC_CERTIFICATE`, `PERMIT_CERTIFICATE` | One metadata JSON item in the same shape, with `uploaded: true`; replaces the existing vehicle/type document | `400` for unsupported type, absent/invalid PDF; `404` for missing vehicle; `413` when too large; `503` if the migration is not applied |
| `GET /api/vehicles/{vehicleId}/documents/{documentType}/content` | Path parameters only | PDF bytes with `Content-Type: application/pdf` and inline content disposition | `400` for unsupported type; `404` for missing vehicle or uploaded document; `503` if the migration is not applied |

The additive migration is `database/migrations/20260926_create_car_documents.sql`. Review and apply it manually to PostgreSQL before using these endpoints; the application does not create the table automatically. PDF bytes are stored in the configured backend storage directory, while the table stores only a generated UUID key and metadata.