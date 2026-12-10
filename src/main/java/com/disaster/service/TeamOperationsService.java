package com.disaster.service;

import com.disaster.exceptions.InvalidIncidentException;
import com.disaster.models.Incident;
import com.disaster.models.IncidentStatus;
import com.disaster.models.ResponseTeam;
import com.disaster.models.TeamStatus;
import com.disaster.models.Volunteer;
import com.disaster.observers.StatusLogger;
import com.disaster.repository.IncidentRepository;
import com.disaster.repository.ResponseTeamRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Team operations module: roster queries, ad-hoc units, leaders, skills,
 * positions, mission lock and demobilization. Dispatch selection stays in the
 * core incident service.
 */
@Service
public class TeamOperationsService {

    private final ResponseTeamRepository responseTeamRepository;
    private final IncidentRepository incidentRepository;
    private final StatusLogger statusLogger;

    @Autowired
    public TeamOperationsService(ResponseTeamRepository responseTeamRepository,
                                 IncidentRepository incidentRepository,
                                 StatusLogger statusLogger) {
        this.responseTeamRepository = responseTeamRepository;
        this.incidentRepository = incidentRepository;
        this.statusLogger = statusLogger;
    }

    /** ADMIN: teams within radiusKm of a point, optionally filtered by skill tag. */
    public List<Map<String, Object>> findNearbyTeams(double lat, double lon, double radiusKm, String skillTag) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ResponseTeam team : responseTeamRepository.findAll()) {
            double dist = team.distanceKmTo(lat, lon);
            if (dist <= radiusKm) {
                boolean skillMatch = skillTag == null || skillTag.isBlank()
                        || (team.getSkillTags() != null && team.getSkillTags().toLowerCase().contains(skillTag.toLowerCase()));
                if (skillMatch) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("teamId", team.getId());
                    item.put("name", team.getName());
                    item.put("specialization", team.getSpecialization());
                    item.put("status", team.getStatus().name());
                    item.put("distanceKm", Math.round(dist * 10.0) / 10.0);
                    item.put("leader", team.getLeaderName());
                    item.put("skillTags", team.getSkillTags());
                    item.put("missionLocked", team.isMissionLocked());
                    result.add(item);
                }
            }
        }
        result.sort((a, b) -> Double.compare((double) a.get("distanceKm"), (double) b.get("distanceKm")));
        return result;
    }

    /** ADMIN: dynamically assemble an ad-hoc unit from members of a team. */
    public synchronized ResponseTeam assembleAdHocUnit(String sourceTeamId, String unitName, int memberCount,
                                                       String leaderName, String adminUsername)
            throws InvalidIncidentException {
        ResponseTeam source = responseTeamRepository.findById(sourceTeamId)
                .orElseThrow(() -> new InvalidIncidentException("Source team not found: " + sourceTeamId));
        if (!(source instanceof Volunteer srcVol)) {
            throw new InvalidIncidentException("Ad-hoc assembly currently supports volunteer units only.");
        }
        if (memberCount < 1 || memberCount > srcVol.getVolunteerMemberCount()) {
            throw new InvalidIncidentException("Member count must be between 1 and " + srcVol.getVolunteerMemberCount());
        }

        Volunteer unit = new Volunteer(
                "TEAM-ADHOC-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(),
                unitName,
                source.getContactNumber(),
                source.getBaseStation(),
                memberCount,
                srcVol.getCommunityDistrict()
        );
        unit.setTeamType(srcVol.getTeamType());
        unit.setLeaderName(leaderName != null ? leaderName : source.getLeaderName());
        unit.setSkillTags(source.getSkillTags());
        unit.setLastLatitude(source.getLastLatitude());
        unit.setLastLongitude(source.getLastLongitude());
        unit.setStatus(TeamStatus.STANDBY);
        return responseTeamRepository.save(unit);
    }

    /** ADMIN: assign/change a team leader. */
    public synchronized ResponseTeam assignTeamLeader(String teamId, String leaderName, String adminUsername)
            throws InvalidIncidentException {
        ResponseTeam team = responseTeamRepository.findById(teamId)
                .orElseThrow(() -> new InvalidIncidentException("Team not found: " + teamId));
        team.setLeaderName(leaderName);
        return responseTeamRepository.save(team);
    }

    /** ADMIN: tag skills & certifications on a team ("first-aid, swift-water"). */
    public synchronized ResponseTeam setTeamSkills(String teamId, String skillTags, String adminUsername)
            throws InvalidIncidentException {
        ResponseTeam team = responseTeamRepository.findById(teamId)
                .orElseThrow(() -> new InvalidIncidentException("Team not found: " + teamId));
        team.setSkillTags(skillTags);
        return responseTeamRepository.save(team);
    }

    /** ADMIN: update live GPS position of a unit (simulated GPS ping / check-in). */
    public synchronized ResponseTeam updateUnitPosition(String teamId, double lat, double lon, String adminUsername)
            throws InvalidIncidentException {
        ResponseTeam team = responseTeamRepository.findById(teamId)
                .orElseThrow(() -> new InvalidIncidentException("Team not found: " + teamId));
        team.setLastLatitude(lat);
        team.setLastLongitude(lon);
        ResponseTeam saved = responseTeamRepository.save(team);

        if (team.getGeofenceRadiusMeters() != null) {
            double driftKm = team.distanceKmTo(team.getBaseLatitude(), team.getBaseLongitude());
            if (driftKm * 1000 > team.getGeofenceRadiusMeters()) {
                statusLogger.logExternal("GEOFENCE_ALARM", "-",
                        team.getId() + " drifted " + Math.round(driftKm * 1000) + "m outside its geofence!");
            }
        }
        return saved;
    }

    /** ADMIN: toggle Mission Lock Mode. */
    public synchronized ResponseTeam toggleMissionLock(String teamId, String adminUsername)
            throws InvalidIncidentException {
        ResponseTeam team = responseTeamRepository.findById(teamId)
                .orElseThrow(() -> new InvalidIncidentException("Team not found: " + teamId));
        team.setMissionLocked(!team.isMissionLocked());
        return responseTeamRepository.save(team);
    }

    /** ADMIN or RESPONSE_TEAM: instant unit demobilization. */
    public synchronized ResponseTeam demobilizeUnit(String teamId, String actorUsername)
            throws InvalidIncidentException {
        ResponseTeam team = responseTeamRepository.findById(teamId)
                .orElseThrow(() -> new InvalidIncidentException("Team not found: " + teamId));

        String incidentId = team.getCurrentIncidentId();
        team.release();
        team.setMissionLocked(false);
        ResponseTeam saved = responseTeamRepository.save(team);

        if (incidentId != null) {
            Incident incident = incidentRepository.findById(incidentId).orElse(null);
            if (incident != null && incident.getAssignedTeamId() != null
                    && incident.getAssignedTeamId().equals(teamId)
                    && incident.getStatus() != IncidentStatus.RESOLVED) {
                incident.setAssignedTeamId(null);
                incident.setStatus(IncidentStatus.VERIFIED);
                incidentRepository.save(incident);
            }
        }
        statusLogger.logExternal("DEMOBILIZED", incidentId != null ? incidentId : "-",
                "Unit " + team.getId() + " demobilized by " + actorUsername);
        return saved;
    }
}
