package com.disaster.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Small offline gazetteer for Bangladesh. Turns a free-text incident location
 * into map coordinates when the reporter did not share GPS coordinates, and
 * provides distance maths for cross-report corroboration.
 */
@Service
public class GeoService {

    public static final double BD_CENTER_LAT = 23.8103;
    public static final double BD_CENTER_LON = 90.4125;

    /** name -> {lat, lon}. Matched case-insensitively as a substring of the location. */
    private static final Map<String, double[]> PLACES = new LinkedHashMap<>();

    static {
        PLACES.put("korail", new double[]{23.7806, 90.4055});
        PLACES.put("mohakhali", new double[]{23.7806, 90.4055});
        PLACES.put("armanitola", new double[]{23.7145, 90.4055});
        PLACES.put("old dhaka", new double[]{23.7145, 90.4055});
        PLACES.put("dhanmondi", new double[]{23.7461, 90.3742});
        PLACES.put("mirpur", new double[]{23.8067, 90.3686});
        PLACES.put("uttara", new double[]{23.8759, 90.3795});
        PLACES.put("gulshan", new double[]{23.7925, 90.4078});
        PLACES.put("motijheel", new double[]{23.7330, 90.4170});
        PLACES.put("savar", new double[]{23.8388, 90.2632});
        PLACES.put("gazipur", new double[]{23.9999, 90.4203});
        PLACES.put("narayanganj", new double[]{23.6238, 90.5000});
        PLACES.put("comilla", new double[]{23.4607, 91.1809});
        PLACES.put("cumilla", new double[]{23.4607, 91.1809});
        PLACES.put("feni", new double[]{23.0159, 91.3976});
        PLACES.put("noakhali", new double[]{22.8696, 91.0995});
        PLACES.put("chattogram", new double[]{22.3569, 91.7832});
        PLACES.put("chittagong", new double[]{22.3569, 91.7832});
        PLACES.put("sitakunda", new double[]{22.6199, 91.6617});
        PLACES.put("coxs bazar", new double[]{21.4272, 92.0058});
        PLACES.put("cox's bazar", new double[]{21.4272, 92.0058});
        PLACES.put("sylhet", new double[]{24.8949, 91.8687});
        PLACES.put("sunamganj", new double[]{25.0658, 91.3950});
        PLACES.put("haor", new double[]{25.0658, 91.3950});
        PLACES.put("moulvibazar", new double[]{24.4829, 91.7774});
        PLACES.put("rangpur", new double[]{25.7439, 89.2752});
        PLACES.put("rajshahi", new double[]{24.3636, 88.6241});
        PLACES.put("khulna", new double[]{22.8456, 89.5403});
        PLACES.put("bagerhat", new double[]{22.6602, 89.7859});
        PLACES.put("satkhira", new double[]{22.7185, 89.0705});
        PLACES.put("barishal", new double[]{22.7010, 90.3538});
        PLACES.put("barisal", new double[]{22.7010, 90.3538});
        PLACES.put("patuakhali", new double[]{22.3596, 90.3299});
        PLACES.put("mymensingh", new double[]{24.7471, 90.4203});
        PLACES.put("jamalpur", new double[]{24.9375, 89.9372});
        PLACES.put("bogura", new double[]{24.8465, 89.3776});
        PLACES.put("bogra", new double[]{24.8465, 89.3776});
        PLACES.put("dinajpur", new double[]{25.6217, 88.6354});
        PLACES.put("tangail", new double[]{24.2513, 89.9167});
        PLACES.put("faridpur", new double[]{23.6070, 89.8429});
        PLACES.put("kushtia", new double[]{23.9013, 89.1206});
        PLACES.put("jashore", new double[]{23.1664, 89.2081});
        PLACES.put("jessore", new double[]{23.1664, 89.2081});
        PLACES.put("dhaka", new double[]{BD_CENTER_LAT, BD_CENTER_LON});
    }

    /** Returns {lat, lon}; uses the given coordinates when they are valid inside Bangladesh. */
    public double[] resolve(String location, Double lat, Double lon) {
        if (lat != null && lon != null && isValid(lat, lon)) {
            return new double[]{lat, lon};
        }
        String key = location == null ? "" : location.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, double[]> place : PLACES.entrySet()) {
            if (key.contains(place.getKey())) {
                return place.getValue().clone();
            }
        }
        // Unknown place: keep the marker inside the country and spread repeats a little.
        double jitter = (Math.abs(key.hashCode()) % 300) / 1000.0 - 0.15;
        return new double[]{BD_CENTER_LAT + jitter, BD_CENTER_LON + jitter};
    }

    public boolean isValid(double lat, double lon) {
        return lat > 20.4 && lat < 26.7 && lon > 88.0 && lon < 92.7;
    }

    /** Great-circle distance in kilometres. */
    public double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
