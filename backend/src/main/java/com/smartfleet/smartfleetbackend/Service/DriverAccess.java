package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component("driverAccess")
public class DriverAccess {

    private static final Logger log = LoggerFactory.getLogger(DriverAccess.class);

    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final TripRepository tripRepository;

    public DriverAccess(
            DriverVehicleAssignmentRepository assignmentRepository,
            TripRepository tripRepository) {
        this.assignmentRepository = assignmentRepository;
        this.tripRepository = tripRepository;
    }

    public boolean canAccessDriver(Long driverId) {
        if (hasFleetManagementRole()) return true;
        Long authenticatedDriverId = authenticatedDriverId();
        return authenticatedDriverId != null && authenticatedDriverId.equals(driverId);
    }

    public boolean canAccessAssignment(Long assignmentId) {
        if (hasFleetManagementRole()) return true;
        Long driverId = authenticatedDriverId();
        var assignment = assignmentRepository.findById(assignmentId);
        Long ownerId = assignment.map(value -> value.getDriver() == null
                ? null : value.getDriver().getDriverId()).orElse(null);
        boolean allowed = driverId != null && driverId.equals(ownerId);
        if (!allowed) {
            log.warn("Driver authorization denied for assignmentId={} tokenDriverId={} ownerDriverId={}",
                    assignmentId, driverId, ownerId);
        }
        return allowed;
    }

    public boolean canAccessTrip(Long tripId) {
        if (hasFleetManagementRole()) return true;
        Long driverId = authenticatedDriverId();
        var trip = tripRepository.findById(tripId);
        Long ownerId = trip.map(value -> value.getDriver() == null
                ? null : value.getDriver().getDriverId()).orElse(null);
        boolean allowed = driverId != null && driverId.equals(ownerId);
        log.info("Trip ownership authorization tripId={} tokenDriverId={} ownerDriverId={} result={}",
                tripId, driverId, ownerId, allowed);
        return allowed;
    }

    private Long authenticatedDriverId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return null;
        }
        Object claim = jwtAuthentication.getToken().getClaims().get("driverId");
        return claim instanceof Number number ? number.longValue() : null;
    }

    private boolean hasFleetManagementRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")
                        || authority.getAuthority().equals("ROLE_MANAGER"));
    }
}
