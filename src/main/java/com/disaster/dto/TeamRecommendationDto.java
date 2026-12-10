package com.disaster.dto;

import java.util.List;
import java.util.Map;

/**
 * One ranked response unit for a dispatch decision.
 *
 * @param score     weighted total, 0..100
 * @param breakdown raw component scores, 0..100, keyed distance/capability/skills/resources/readiness
 * @param reasons   short, human-readable reasons for the rank
 */
public class TeamRecommendationDto {

    private final String teamId;
    private final String teamName;
    private final String specialization;
    private final String status;
    private final boolean eligible;
    private final double score;
    private final Double distanceKm;
    private final Map<String, Double> breakdown;
    private final List<String> reasons;
    private final String skills;
    private final String leaderName;
    private final Integer memberCount;

    public TeamRecommendationDto(String teamId, String teamName, String specialization, String status,
                                 boolean eligible, double score, Double distanceKm,
                                 Map<String, Double> breakdown, List<String> reasons,
                                 String skills, String leaderName, Integer memberCount) {
        this.teamId = teamId;
        this.teamName = teamName;
        this.specialization = specialization;
        this.status = status;
        this.eligible = eligible;
        this.score = score;
        this.distanceKm = distanceKm;
        this.breakdown = breakdown;
        this.reasons = reasons;
        this.skills = skills;
        this.leaderName = leaderName;
        this.memberCount = memberCount;
    }

    public String getTeamId() { return teamId; }
    public String getTeamName() { return teamName; }
    public String getSpecialization() { return specialization; }
    public String getStatus() { return status; }
    public boolean isEligible() { return eligible; }
    public double getScore() { return score; }
    public Double getDistanceKm() { return distanceKm; }
    public Map<String, Double> getBreakdown() { return breakdown; }
    public List<String> getReasons() { return reasons; }
    public String getSkills() { return skills; }
    public String getLeaderName() { return leaderName; }
    public Integer getMemberCount() { return memberCount; }
}
