package com.shiftmate.core;

import java.util.List;
import java.util.Set;

/**
 * Strategy pattern: the rest of the app only depends on this interface,
 * so the scoring rules can be swapped (e.g. a different weighting for
 * event organisers) without touching the services.
 */
public interface MatchingStrategy {

    MatchResult evaluate(StudentInput student, ShiftInput shift);

    record StudentInput(long id, Double lat, Double lng, double maxTravelKm, int reliability,
                        Set<String> preferredRoles, List<TimeRange> availability,
                        List<TimeRange> commitments) {
    }

    record ShiftInput(long id, double lat, double lng, String role, TimeRange time, int minReliability) {
    }

    record MatchResult(boolean eligible, int score, double availability, Double distanceKm,
                       double distanceScore, double reliability, double roleFit, String reason) {
    }
}
