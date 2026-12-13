package com.shiftmate.core;

/**
 * Computes a student's reliability score (0-100).
 *
 * score = 50% attendance + 20% punctuality + 30% rating
 *
 * Each part uses a Bayesian average: every student starts with a few
 * "imaginary" average shifts (the prior). This stops a brand-new student
 * with one 5-star shift from jumping straight to 100, and stops a single
 * bad night from destroying an otherwise good record.
 */
public final class ReliabilityCalculator {

    public static final double PRIOR_WEIGHT = 3.0;
    public static final double PRIOR_ATTENDANCE = 0.8;
    public static final double PRIOR_PUNCTUALITY = 0.8;
    public static final double PRIOR_RATING = 4.0;

    public static final double W_ATTENDANCE = 0.5;
    public static final double W_PUNCTUALITY = 0.2;
    public static final double W_RATING = 0.3;

    /** A cancellation less than 24h before the shift counts as half a no-show. */
    public static final double LATE_CANCEL_PENALTY = 0.5;

    private ReliabilityCalculator() {
    }

    public record Inputs(int completed, int noShows, int lateCancellations, int lateCheckIns,
                         double ratingAvg, int ratingCount) {
    }

    public static int score(Inputs in) {
        double attendance = (in.completed() + PRIOR_WEIGHT * PRIOR_ATTENDANCE)
                / (in.completed() + in.noShows() + LATE_CANCEL_PENALTY * in.lateCancellations() + PRIOR_WEIGHT);

        double onTime = Math.max(0, in.completed() - in.lateCheckIns());
        double punctuality = (onTime + PRIOR_WEIGHT * PRIOR_PUNCTUALITY) / (in.completed() + PRIOR_WEIGHT);

        double rating = (in.ratingAvg() * in.ratingCount() + PRIOR_WEIGHT * PRIOR_RATING)
                / (in.ratingCount() + PRIOR_WEIGHT);
        double ratingNorm = (rating - 1.0) / 4.0;

        double s = W_ATTENDANCE * attendance + W_PUNCTUALITY * punctuality + W_RATING * ratingNorm;
        return (int) Math.round(Math.max(0, Math.min(1, s)) * 100);
    }
}
