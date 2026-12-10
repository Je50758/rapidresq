package com.disaster.service;

import com.disaster.dto.TeamRecommendationDto;
import com.disaster.models.DisasterType;
import com.disaster.models.Incident;
import com.disaster.models.Resource;
import com.disaster.models.ResponseTeam;
import com.disaster.models.TeamStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Weighted, explainable dispatch ranking.
 *
 * <p>Each unit gets a score from five parts. The weights add up to 1.0:</p>
 * <ul>
 *   <li>distance 0.40 — nearer is better (zero at 25 km)</li>
 *   <li>capability 0.30 — the unit is trained for this disaster type</li>
 *   <li>skills 0.15 — skill tags match the disaster</li>
 *   <li>resources 0.10 — carries useful, working equipment</li>
 *   <li>readiness 0.05 — available now, not on standby or locked</li>
 * </ul>
 *
 * <p>The ranking is advice, not a rule. A dispatcher still chooses and confirms.</p>
 */
@Service
public class DispatchRecommendationService {

    private final GeoService geoService;

    public static final Map<String, Double> WEIGHTS;

    static {
        Map<String, Double> w = new LinkedHashMap<>();
        w.put("distance", 0.40);
        w.put("capability", 0.30);
        w.put("skills", 0.15);
        w.put("resources", 0.10);
        w.put("readiness", 0.05);
        WEIGHTS = Collections.unmodifiableMap(w);
    }

    private static final Map<DisasterType, Set<String>> EXPECTED_SKILLS = Map.of(
            DisasterType.FIRE, Set.of("fire", "first-aid", "hazmat"),
            DisasterType.FLOOD, Set.of("water", "boat", "swim", "rescue"),
            DisasterType.ACCIDENT, Set.of("first-aid", "trauma", "medical"),
            DisasterType.EARTHQUAKE, Set.of("search", "rescue", "heavy", "structural")
    );

    @Autowired
    public DispatchRecommendationService(GeoService geoService) {
        this.geoService = geoService;
    }

    private static final Map<DisasterType, Set<Resource.Type>> USEFUL_RESOURCES = Map.of(
            DisasterType.FIRE, Set.of(Resource.Type.VEHICLE, Resource.Type.EQUIPMENT, Resource.Type.RESCUE_GEAR),
            DisasterType.FLOOD, Set.of(Resource.Type.RESCUE_GEAR, Resource.Type.VEHICLE, Resource.Type.COMMUNICATION_KIT),
            DisasterType.ACCIDENT, Set.of(Resource.Type.MEDICAL_UNIT, Resource.Type.VEHICLE, Resource.Type.COMMUNICATION_KIT),
            DisasterType.EARTHQUAKE, Set.of(Resource.Type.HEAVY_EQUIPMENT, Resource.Type.RESCUE_GEAR, Resource.Type.VEHICLE)
    );

    public List<TeamRecommendationDto> rank(Incident incident, Collection<ResponseTeam> teams) {
        List<TeamRecommendationDto> result = new ArrayList<>();
        for (ResponseTeam team : teams) {
            result.add(score(incident, team));
        }
        result.sort((a, b) -> {
            if (a.isEligible() != b.isEligible()) return a.isEligible() ? -1 : 1;
            int byScore = Double.compare(b.getScore(), a.getScore());
            if (byScore != 0) return byScore;
            return Double.compare(
                    a.getDistanceKm() != null ? a.getDistanceKm() : Double.MAX_VALUE,
                    b.getDistanceKm() != null ? b.getDistanceKm() : Double.MAX_VALUE);
        });
        return result;
    }

    private TeamRecommendationDto score(Incident incident, ResponseTeam team) {
        List<String> reasons = new ArrayList<>();
        Map<String, Double> breakdown = new LinkedHashMap<>();

        double[] incidentPoint = geoService.resolve(incident.getLocation(),
                incident.getLatitude() != 0 ? incident.getLatitude() : null,
                incident.getLongitude() != 0 ? incident.getLongitude() : null);

        double teamLat = team.getLastLatitude();
        double teamLon = team.getLastLongitude();
        if (!geoService.isValid(teamLat, teamLon)) {
            teamLat = team.getBaseLatitude();
            teamLon = team.getBaseLongitude();
        }

        Double distanceKm = null;
        double distanceScore;
        if (geoService.isValid(teamLat, teamLon)) {
            distanceKm = round1(geoService.distanceKm(teamLat, teamLon, incidentPoint[0], incidentPoint[1]));
            distanceScore = clamp(100 - (distanceKm / 25.0) * 100);
            reasons.add(distanceKm + " km from the incident");
        } else {
            distanceScore = 55;
            reasons.add("Distance unknown (no unit position)");
        }

        boolean capable = team.canHandle(incident);
        double capabilityScore = capable ? specializationFit(team, incident.getDisasterType(), reasons) : 0;
        if (!capable) {
            reasons.add("Not trained for " + incident.getDisasterType().name());
        }

        double skillScore = skillScore(incident.getDisasterType(), team.getSkillTags(), reasons);
        double resourceScore = resourceScore(incident.getDisasterType(), team.getResources(), reasons);

        double readinessScore;
        if (team.isAvailable()) {
            readinessScore = 100;
            reasons.add("Available now");
        } else if (team.getStatus() == TeamStatus.STANDBY) {
            readinessScore = 55;
            reasons.add("On standby");
        } else if (team.isMissionLocked()) {
            readinessScore = 0;
            reasons.add("Mission lock is on");
        } else {
            readinessScore = 0;
            reasons.add("Already deployed");
        }
        if (team.getMemberCount() != null && team.getMemberCount() > 0) {
            reasons.add(team.getMemberCount() + " members");
        }

        breakdown.put("distance", round1(distanceScore));
        breakdown.put("capability", round1(capabilityScore));
        breakdown.put("skills", round1(skillScore));
        breakdown.put("resources", round1(resourceScore));
        breakdown.put("readiness", round1(readinessScore));

        double total = distanceScore * WEIGHTS.get("distance")
                + capabilityScore * WEIGHTS.get("capability")
                + skillScore * WEIGHTS.get("skills")
                + resourceScore * WEIGHTS.get("resources")
                + readinessScore * WEIGHTS.get("readiness");

        boolean eligible = capable && team.isAvailable();
        return new TeamRecommendationDto(
                team.getId(), team.getName(), team.getSpecialization(),
                team.getStatus() != null ? team.getStatus().name() : "UNKNOWN",
                eligible, round1(total), distanceKm, breakdown, reasons,
                team.getSkillTags(), team.getLeaderName(), team.getMemberCount());
    }


    /**
     * 100 for the unit built for this disaster, 75 for a capable support unit,
     * 60 for a general volunteer unit. The reason text explains the difference.
     */
    private double specializationFit(ResponseTeam team, DisasterType type, List<String> reasons) {
        String className = team.getClass().getSimpleName();
        boolean primary = switch (type) {
            case FIRE -> className.equals("FireBrigade");
            case FLOOD, EARTHQUAKE -> className.equals("RescueTeam");
            case ACCIDENT -> className.equals("MedicalTeam");
        };
        if (primary) {
            reasons.add("Primary unit for " + type.name());
            return 100;
        }
        if (className.equals("Volunteer")) {
            reasons.add("General volunteer support");
            return 60;
        }
        reasons.add("Support unit for " + type.name());
        return 75;
    }

    private double skillScore(DisasterType type, String skillTags, List<String> reasons) {
        Set<String> expected = EXPECTED_SKILLS.getOrDefault(type, Set.of());
        if (expected.isEmpty()) {
            return 60;
        }
        if (skillTags == null || skillTags.isBlank()) {
            reasons.add("No skill tags recorded");
            return 30;
        }
        String tags = skillTags.toLowerCase(Locale.ROOT);
        long matches = expected.stream().filter(tags::contains).count();
        if (matches > 0) {
            reasons.add("Skill match: " + matches + " relevant tag(s)");
            return 100;
        }
        reasons.add("Skill tags do not match this disaster");
        return 40;
    }

    private double resourceScore(DisasterType type, List<Resource> resources, List<String> reasons) {
        if (resources == null || resources.isEmpty()) {
            reasons.add("No equipment listed");
            return 20;
        }
        Set<Resource.Type> useful = USEFUL_RESOURCES.getOrDefault(type, Set.of());
        long working = resources.stream()
                .filter(r -> r.getQuantity() > 0)
                .filter(r -> useful.contains(r.getType()))
                .count();
        if (working == 0) {
            reasons.add("No useful equipment for this disaster");
            return 30;
        }
        reasons.add(working + " useful equipment type(s)");
        return Math.min(100, 40 + working * 20);
    }

    private double clamp(double v) {
        return Math.max(0, Math.min(100, v));
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
