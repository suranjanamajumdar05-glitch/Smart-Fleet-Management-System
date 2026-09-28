package com.smartfleet.smartfleetbackend.dto;

public record GeocodingResult(
        String name,
        String displayName,
        String locality,
        String postcode,
        double latitude,
        double longitude) {
}
