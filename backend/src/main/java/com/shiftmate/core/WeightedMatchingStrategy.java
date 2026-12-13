package com.shiftmate.core;

/**
 * Default matching: a weighted sum of four factors, each between 0 and 1.
 *
 *   availability  35%  how much of the shift falls inside the student's free time
 *   distance      25%  closer is better (relative to the student's travel limit)
 *   reliability   30%  the student's reliability score / 100
 *   role fit      10%  is this one of the student's preferred roles?
 *
 * Hard rules (make a student ineligible no matter the score):
 *   - already booked for an overlapping shift
 *   - reliability below the business's minimum
 *   - venue further than the student's travel limit
 *   - availability given, but none of it covers the shift
 */
public class WeightedMatchingStrategy implements MatchingStrategy {

    private final double wAvailability;
    private final double wDistance;
    private final double wReliability;
    private final double wRole;

    public WeightedMatchingStrategy() {
        this(0.35, 0.25, 0.30, 0.10);
    }

    public WeightedMatchingStrategy(double wAvailability, double wDistance, double wReliability, double wRole) {
        double sum = wAvailability + wDistance + wReliability + wRole;
        if (Math.abs(sum - 1.0) > 1e-9) {
            throw new IllegalArgumentException("Weights must add up to 1");
        }
        this.wAvailability = wAvailability;
        this.wDistance = wDistance;
        this.wReliability = wReliability;
        this.wRole = wRole;
    }

    @Override
    public MatchResult evaluate(StudentInput student, ShiftInput shift) {
        String reason = null;

        // 1. Double-booking check
        if (student.commitments() != null) {
            for (TimeRange c : student.commitments()) {
                if (c.overlaps(shift.time())) {
                    reason = "Clashes with another shift you have accepted";
                    break;
                }
            }
        }

        // 2. Reliability threshold
        if (reason == null && student.reliability() < shift.minReliability()) {
            reason = "Needs reliability " + shift.minReliability() + "+";
        }

        // 3. Distance
        Double distanceKm = null;
        double distanceScore = 0.5; // unknown location -> neutral
        if (student.lat() != null && student.lng() != null) {
            distanceKm = Geo.distanceKm(student.lat(), student.lng(), shift.lat(), shift.lng());
            double limit = student.maxTravelKm() > 0 ? student.maxTravelKm() : 10.0;
            distanceScore = clamp(1.0 - 0.7 * (distanceKm / limit));
            if (reason == null && distanceKm > limit) {
                reason = String.format("Too far (%.1f km, your limit is %.0f km)", distanceKm, limit);
            }
        }

        // 4. Availability
        double availability;
        if (student.availability() == null || student.availability().isEmpty()) {
            availability = 0.5; // student hasn't told us -> neutral
        } else {
            availability = shift.time().coveredBy(student.availability());
            if (reason == null && availability == 0.0) {
                reason = "Outside your availability";
            }
        }

        // 5. Role preference
        double roleFit;
        if (student.preferredRoles() == null || student.preferredRoles().isEmpty()) {
            roleFit = 0.7;
        } else {
            roleFit = student.preferredRoles().contains(shift.role()) ? 1.0 : 0.4;
        }

        double reliability = clamp(student.reliability() / 100.0);
        double raw = wAvailability * availability + wDistance * distanceScore
                + wReliability * reliability + wRole * roleFit;
        int score = (int) Math.round(clamp(raw) * 100);

        return new MatchResult(reason == null, score, round2(availability), distanceKm == null ? null : round2(distanceKm),
                round2(distanceScore), round2(reliability), round2(roleFit), reason);
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
