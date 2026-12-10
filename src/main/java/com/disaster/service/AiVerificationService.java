package com.disaster.service;

import com.disaster.models.Incident;
import com.disaster.models.IncidentStatus;
import com.disaster.models.MissionReport;
import com.disaster.models.User;
import com.disaster.repository.IncidentRepository;
import com.disaster.repository.MissionReportRepository;
import com.disaster.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rule-based authenticity engine for incident reports. It merges every signal
 * the system holds (reporter history, crowd confirmations, nearby reports,
 * location precision, description quality, casualty/severity consistency,
 * season and mission records) into one trust score from 0 to 100.
 *
 * <p>The engine is deterministic and uses no outside service, so it works
 * offline and gives the same result for the same data.</p>
 */
@Service
public class AiVerificationService {

    private static final int MAX_SCORE = 100;

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final MissionReportRepository missionReportRepository;
    private final GeoService geoService;

    @Autowired
    public AiVerificationService(IncidentRepository incidentRepository,
                                 UserRepository userRepository,
                                 MissionReportRepository missionReportRepository,
                                 GeoService geoService) {
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
        this.missionReportRepository = missionReportRepository;
        this.geoService = geoService;
    }

    /**
     * Full assessment with every merged signal, for administrators.
     */
    public Map<String, Object> assess(Incident incident) {
        List<Map<String, Object>> factors = new ArrayList<>();
        double total = 0;

        // 1. Reporter history (25 points)
        User reporter = userRepository.findById(incident.getReporterUsername()).orElse(null);
        int trust = reporter != null ? reporter.getTrustScore() : incident.getReporterTrustScore();
        long hoaxes = countFalseAlarms(incident.getReporterUsername());
        double reporterPoints = 25.0 * (trust / 100.0);
        reporterPoints -= Math.min(20, hoaxes * 7);
        reporterPoints = Math.max(0, reporterPoints);
        total += reporterPoints;
        factors.add(factor("Reporter history",
                reporterPoints, 25,
                reporter == null ? "Reporter account history is not available." :
                        "Trust score " + trust + "/100" + (hoaxes > 0 ? ", " + hoaxes + " past false alarm(s)" : ", no past false alarms") + "."));

        // 2. Independent confirmations (15 points)
        int extraReports = Math.max(0, incident.getReportCount() - 1);
        double confirmPoints = Math.min(15, extraReports * 7.0);
        total += confirmPoints;
        factors.add(factor("Independent confirmations",
                confirmPoints, 15,
                extraReports == 0 ? "No other citizen has confirmed this report yet."
                        : extraReports + " other citizen report(s) agree with this incident."));

        // 3. Location precision (10 points)
        double lat = incident.getLatitude();
        double lon = incident.getLongitude();
        boolean gps = geoService.isValid(lat, lon);
        String placeGuess = incident.getLocation() == null ? "" : incident.getLocation().toLowerCase(Locale.ROOT);
        boolean named = !placeGuess.isBlank();
        double locationPoints = gps ? 10 : (named ? 6 : 0);
        total += locationPoints;
        factors.add(factor("Location precision",
                locationPoints, 10,
                gps ? "GPS coordinates inside Bangladesh are attached."
                        : named ? "Only a text address is given; map position is estimated." : "No usable location."));

        // 4. Description quality (10 points)
        String desc = incident.getDescription() == null ? "" : incident.getDescription();
        int words = desc.trim().isEmpty() ? 0 : desc.trim().split("\\s+").length;
        boolean hasNumbers = desc.matches(".*\\d.*");
        boolean hasLandmark = desc.toLowerCase(Locale.ROOT).matches(".*(road|street|bazar|market|bridge|school|hospital|slum|highway|station|building|house|area|colony|ward).*");
        double descPoints = Math.min(6, words / 10.0) + (hasNumbers ? 2 : 0) + (hasLandmark ? 2 : 0);
        descPoints = Math.min(10, descPoints);
        total += descPoints;
        factors.add(factor("Description quality",
                descPoints, 10,
                words + " word(s)" + (hasNumbers ? ", numbers given" : "") + (hasLandmark ? ", landmark named" : "") + "."));

        // 5. Cross-report corroboration (20 points)
        double crossPoints = 0;
        String crossDetail = "No other report of this type nearby in the last 6 hours.";
        for (Incident other : incidentRepository.findAll()) {
            if (other.getId().equals(incident.getId())) continue;
            if (other.getDisasterType() != incident.getDisasterType()) continue;
            Duration age = Duration.between(other.getTimestamp(), LocalDateTime.now()).abs();
            if (age.toHours() > 6) continue;
            double[] a = geoService.resolve(incident.getLocation(), gps ? lat : null, gps ? lon : null);
            double[] b = geoService.resolve(other.getLocation(), null, null);
            if (geoService.distanceKm(a[0], a[1], b[0], b[1]) <= 3.0) {
                boolean verified = other.getStatus() == IncidentStatus.VERIFIED
                        || other.getStatus() == IncidentStatus.IN_PROGRESS
                        || other.getStatus() == IncidentStatus.RESOLVED;
                crossPoints = Math.min(20, crossPoints + (verified ? 12 : 5));
                crossDetail = "Nearby report " + other.getId() + " (" + other.getStatus().name().toLowerCase(Locale.ROOT) + ") matches this one.";
            }
        }
        total += crossPoints;
        factors.add(factor("Cross-report corroboration", crossPoints, 20, crossDetail));

        // 6. Severity / casualty consistency (10 points)
        double consistencyPoints;
        String consistencyDetail;
        int injured = incident.getInjuredCount();
        switch (incident.getSeverity()) {
            case CRITICAL -> {
                consistencyPoints = injured > 0 ? 10 : 7;
                consistencyDetail = injured > 0 ? "Critical threat with casualties reported." : "Critical threat, but no casualties are listed.";
            }
            case HIGH -> {
                consistencyPoints = injured > 0 ? 9 : 7;
                consistencyDetail = "High threat with " + injured + " injured.";
            }
            case MODERATE -> {
                consistencyPoints = injured <= 5 ? 8 : 5;
                consistencyDetail = "Moderate threat with " + injured + " injured.";
            }
            default -> {
                consistencyPoints = injured == 0 ? 8 : 5;
                consistencyDetail = "Low threat with " + injured + " injured.";
            }
        }
        total += consistencyPoints;
        factors.add(factor("Severity consistency", consistencyPoints, 10, consistencyDetail));

        // 7. Season plausibility (5 points)
        Month month = LocalDateTime.now().getMonth();
        boolean monsoon = month.getValue() >= 5 && month.getValue() <= 10;
        boolean dry = !monsoon;
        boolean plausible = switch (incident.getDisasterType()) {
            case FLOOD -> monsoon;
            case FIRE -> true;
            case EARTHQUAKE -> true;
            case ACCIDENT -> true;
        };
        double seasonPoints = plausible ? 5 : 2;
        total += seasonPoints;
        factors.add(factor("Season plausibility", seasonPoints, 5,
                plausible ? "Typical for this time of year." : "Less common for this time of year."));

        // 8. Mission records (5 points)
        double missionPoints = 0;
        String missionDetail = "No field mission record for this incident.";
        List<MissionReport> reports = missionReportRepository.findByIncidentId(incident.getId());
        if (!reports.isEmpty()) {
            missionPoints = 5;
            missionDetail = reports.size() + " field mission report(s) on record.";
        }
        total += missionPoints;
        factors.add(factor("Field mission records", missionPoints, 5, missionDetail));

        int score = (int) Math.round(Math.max(0, Math.min(MAX_SCORE, total)));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("incidentId", incident.getId());
        out.put("aiScore", score);
        out.put("verdict", verdict(score));
        out.put("summary", summary(score, incident));
        out.put("recommendation", recommendation(score, incident));
        out.put("factors", factors);
        out.put("generatedAt", LocalDateTime.now().toString());
        return out;
    }

    /** Short score + verdict used on the map. */
    public Map<String, Object> summary(Incident incident) {
        int score = (int) Math.round(score(incident));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("aiScore", score);
        out.put("aiVerdict", verdict(score));
        return out;
    }

    private double score(Incident incident) {
        Object raw = assess(incident).get("aiScore");
        return raw instanceof Integer i ? i : 0;
    }

    private long countFalseAlarms(String username) {
        if (username == null) return 0;
        return incidentRepository.findAll().stream()
                .filter(i -> username.equalsIgnoreCase(i.getReporterUsername()))
                .filter(i -> i.getDescription() != null
                        && i.getDescription().toUpperCase(Locale.ROOT).contains("FALSE ALARM"))
                .count();
    }

    private Map<String, Object> factor(String name, double points, int max, String detail) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("name", name);
        f.put("points", Math.round(points * 10) / 10.0);
        f.put("maxPoints", max);
        f.put("passed", points >= max * 0.6);
        f.put("detail", detail);
        return f;
    }

    private String verdict(int score) {
        if (score >= 75) return "LIKELY_AUTHENTIC";
        if (score >= 45) return "NEEDS_REVIEW";
        return "SUSPICIOUS";
    }

    private String summary(int score, Incident incident) {
        String head = score >= 75 ? "Most signals support this report."
                : score >= 45 ? "Some signals are missing; a human check is advised."
                : "Several signals conflict with this report.";
        return head + " " + incident.getId() + " scores " + score + "/100.";
    }

    private String recommendation(int score, Incident incident) {
        if (incident.getStatus() != IncidentStatus.REPORTED) {
            return "No automatic change: the incident is already " + incident.getStatus().name().toLowerCase(Locale.ROOT) + ".";
        }
        if (score >= 80) return "Safe to auto-verify and dispatch the nearest unit.";
        if (score >= 45) return "Run one manual check (call back the reporter or send a nearby unit) before dispatch.";
        return "Treat as suspicious: call back the reporter and check nearby reports before dispatch.";
    }
}
