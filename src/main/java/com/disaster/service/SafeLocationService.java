package com.disaster.service;

import com.disaster.dto.SafeLocationDto;
import com.disaster.dto.SafeLocationRequest;
import com.disaster.exceptions.ResourceNotFoundException;
import com.disaster.models.SafeLocation;
import com.disaster.repository.SafeLocationRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Public shelter and hospital finder plus staff editing.
 *
 * <p>The public list contains only active facilities. Staff can list all of them,
 * create a new one and update or deactivate an existing one. Distances are
 * straight-line kilometres from a supplied point, using the same formula as the
 * incident assistance list.</p>
 */
@Service
public class SafeLocationService {

    private final SafeLocationRepository repository;

    public SafeLocationService(SafeLocationRepository repository) {
        this.repository = repository;
    }

    /** Public search. Inactive facilities are never returned. */
    public List<SafeLocationDto> search(String q, String type, Integer minCapacity,
                                        Double latitude, Double longitude, Double radiusKm) {
        List<SafeLocation> all = repository.findByActiveTrue();
        return filterAndSort(all, q, type, minCapacity, latitude, longitude, radiusKm);
    }

    /** Staff view: every facility, active or not. */
    public List<SafeLocationDto> listAll(String q, String type, Integer minCapacity,
                                         Double latitude, Double longitude, Double radiusKm) {
        return filterAndSort(repository.findAll(), q, type, minCapacity, latitude, longitude, radiusKm);
    }

    public SafeLocationDto get(String id) {
        SafeLocation loc = find(id);
        if (!loc.isActive()) {
            throw new ResourceNotFoundException("Facility " + id + " is not available.");
        }
        return SafeLocationDto.from(loc, null);
    }

    public SafeLocationDto getForStaff(String id) {
        return SafeLocationDto.from(find(id), null);
    }

    public SafeLocationDto create(SafeLocationRequest request) {
        SafeLocation loc = new SafeLocation();
        loc.setLocationId(nextId());
        apply(loc, request);
        loc.setActive(request.getActive() == null || request.getActive());
        return SafeLocationDto.from(repository.save(loc), null);
    }

    public SafeLocationDto update(String id, SafeLocationRequest request) {
        SafeLocation loc = find(id);
        apply(loc, request);
        if (request.getActive() != null) {
            loc.setActive(request.getActive());
        }
        return SafeLocationDto.from(repository.save(loc), null);
    }

    public SafeLocationDto setActive(String id, boolean active) {
        SafeLocation loc = find(id);
        loc.setActive(active);
        return SafeLocationDto.from(repository.save(loc), null);
    }

    public List<String> typeOptions() {
        List<String> options = new ArrayList<>();
        for (SafeLocation.LocationType type : SafeLocation.LocationType.values()) {
            options.add(type.name() + "|" + type.getLabel());
        }
        return options;
    }

    private List<SafeLocationDto> filterAndSort(List<SafeLocation> source, String q, String type,
                                                Integer minCapacity, Double latitude, Double longitude,
                                                Double radiusKm) {
        String text = q != null ? q.trim().toLowerCase(Locale.ROOT) : "";
        String wantedType = parseType(type);
        boolean hasPoint = isValid(latitude, longitude);
        double limit = radiusKm != null && radiusKm > 0 ? radiusKm : 0;

        List<SafeLocationDto> result = new ArrayList<>();
        for (SafeLocation loc : source) {
            if (!text.isEmpty()) {
                String haystack = ((loc.getName() != null ? loc.getName() : "") + " "
                        + (loc.getAddress() != null ? loc.getAddress() : "")).toLowerCase(Locale.ROOT);
                if (!haystack.contains(text)) continue;
            }
            if (wantedType != null && (loc.getType() == null || !wantedType.equals(loc.getType().name()))) {
                continue;
            }
            if (minCapacity != null && loc.getCapacityPersons() < minCapacity) continue;

            Double distance = hasPoint ? loc.distanceKmTo(latitude, longitude) : null;
            if (hasPoint && limit > 0 && distance != null && distance > limit) continue;
            result.add(SafeLocationDto.from(loc, distance));
        }

        if (hasPoint) {
            result.sort(Comparator.comparing(SafeLocationDto::distanceKm,
                    Comparator.nullsLast(Comparator.naturalOrder())));
        } else {
            result.sort(Comparator.comparing(SafeLocationDto::name,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        }
        return result;
    }

    private void apply(SafeLocation loc, SafeLocationRequest request) {
        loc.setName(trim(request.getName()));
        loc.setAddress(trim(request.getAddress()));
        loc.setType(request.getType());
        loc.setLatitude(request.getLatitude() != null ? request.getLatitude() : 0);
        loc.setLongitude(request.getLongitude() != null ? request.getLongitude() : 0);
        loc.setCapacityPersons(request.getCapacityPersons());
        loc.setContactNumber(trim(request.getContactNumber()));
        loc.setHasWaterSupply(request.isHasWaterSupply());
        loc.setHasMedicalPoint(request.isHasMedicalPoint());
        if (loc.getCreatedTimestamp() == null) {
            loc.setCreatedTimestamp(java.time.LocalDateTime.now());
        }
    }

    private SafeLocation find(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Facility " + id + " was not found."));
    }

    /** Next free SAFE-nn id, based on the highest number already stored. */
    private String nextId() {
        int max = 0;
        for (SafeLocation loc : repository.findAll()) {
            String id = loc.getLocationId();
            if (id != null && id.startsWith("SAFE-")) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(5)));
                } catch (NumberFormatException ignored) {
                    // A custom id does not block numbering.
                }
            }
        }
        return String.format(Locale.ROOT, "SAFE-%02d", max + 1);
    }

    private static String parseType(String type) {
        if (type == null || type.isBlank()) return null;
        String value = type.trim().toUpperCase(Locale.ROOT);
        try {
            return SafeLocation.LocationType.valueOf(value).name();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown facility type: " + type
                    + ". Use one of: SHELTER, SCHOOL, MOSQUE, OPEN_FIELD, HOSPITAL, COMMUNITY_CENTER.");
        }
    }

    private static boolean isValid(Double lat, Double lon) {
        return lat != null && lon != null
                && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180
                && !(lat == 0 && lon == 0);
    }

    private static String trim(String value) {
        return value != null ? value.trim() : null;
    }
}
