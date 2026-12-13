package com.shiftmate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shiftmate.core.MatchingStrategy.MatchResult;
import com.shiftmate.core.MatchingStrategy.ShiftInput;
import com.shiftmate.core.MatchingStrategy.StudentInput;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CoreLogicTest {

    private static final LocalDateTime FRI_8PM = LocalDateTime.of(2026, 11, 20, 20, 0);

    // ---------- Geo ----------

    @Test
    void haversineDistanceIsCorrect() {
        // Patiala bus stand -> Thapar Institute is roughly 3.4 km
        double d = Geo.distanceKm(30.3398, 76.3869, 30.3564, 76.3647);
        assertTrue(d > 2.5 && d < 3.5, "got " + d);
        assertEquals(0.0, Geo.distanceKm(30.0, 76.0, 30.0, 76.0), 1e-9);
        // Delhi -> Mumbai is about 1150 km
        double dm = Geo.distanceKm(28.6139, 77.2090, 19.0760, 72.8777);
        assertTrue(dm > 1100 && dm < 1200, "got " + dm);
    }

    // ---------- TimeRange ----------

    @Test
    void coverageMergesOverlappingWindowsAndCrossesMidnight() {
        TimeRange shift = new TimeRange(FRI_8PM, FRI_8PM.plusHours(6)); // 8pm -> 2am
        List<TimeRange> windows = List.of(
                new TimeRange(FRI_8PM.minusHours(2), FRI_8PM.plusHours(2)),   // 6pm-10pm
                new TimeRange(FRI_8PM.plusHours(1), FRI_8PM.plusHours(3)));   // 9pm-11pm (overlaps)
        assertEquals(0.5, shift.coveredBy(windows), 1e-9);                     // 8pm-11pm of 8pm-2am
        assertEquals(1.0, shift.coveredBy(List.of(new TimeRange(FRI_8PM.minusDays(1), FRI_8PM.plusDays(1)))), 1e-9);
        assertEquals(0.0, shift.coveredBy(List.of(new TimeRange(FRI_8PM.plusHours(7), FRI_8PM.plusHours(9)))), 1e-9);
        assertEquals(0.0, shift.coveredBy(List.of()), 1e-9);
    }

    // ---------- Reliability ----------

    @Test
    void newStudentStartsAroundSeventyNine() {
        int s = ReliabilityCalculator.score(new ReliabilityCalculator.Inputs(0, 0, 0, 0, 0, 0));
        assertEquals(79, s);
    }

    @Test
    void reliabilityRewardsGoodRecordAndPunishesNoShows() {
        int good = ReliabilityCalculator.score(new ReliabilityCalculator.Inputs(10, 0, 0, 0, 5.0, 10));
        int bad = ReliabilityCalculator.score(new ReliabilityCalculator.Inputs(2, 3, 1, 1, 3.0, 2));
        int lateCanceller = ReliabilityCalculator.score(new ReliabilityCalculator.Inputs(10, 0, 4, 0, 5.0, 10));
        assertTrue(good >= 93, "good=" + good);
        assertTrue(bad < 60, "bad=" + bad);
        assertTrue(lateCanceller < good, "late cancellations should lower the score");
    }

    // ---------- Matching ----------

    private StudentInput student(Double lat, Double lng, int reliability, Set<String> roles,
                                 List<TimeRange> availability, List<TimeRange> commitments) {
        return new StudentInput(1L, lat, lng, 10.0, reliability, roles, availability, commitments);
    }

    private ShiftInput shift(int minReliability) {
        return new ShiftInput(5L, 30.3398, 76.3869, "SERVER", new TimeRange(FRI_8PM, FRI_8PM.plusHours(5)), minReliability);
    }

    @Test
    void perfectCandidateScoresHigh() {
        MatchingStrategy strategy = new WeightedMatchingStrategy();
        MatchResult r = strategy.evaluate(
                student(30.3400, 76.3870, 95, Set.of("SERVER"),
                        List.of(new TimeRange(FRI_8PM.minusHours(1), FRI_8PM.plusHours(6))), List.of()),
                shift(0));
        assertTrue(r.eligible());
        assertNull(r.reason());
        assertTrue(r.score() >= 95, "score=" + r.score());
    }

    @Test
    void hardRulesMakeStudentIneligible() {
        MatchingStrategy strategy = new WeightedMatchingStrategy();
        TimeRange free = new TimeRange(FRI_8PM.minusHours(1), FRI_8PM.plusHours(6));

        MatchResult clash = strategy.evaluate(student(30.34, 76.39, 90, Set.of(), List.of(free),
                List.of(new TimeRange(FRI_8PM.plusHours(2), FRI_8PM.plusHours(4)))), shift(0));
        assertFalse(clash.eligible());
        assertTrue(clash.reason().startsWith("Clashes"));

        MatchResult lowRel = strategy.evaluate(student(30.34, 76.39, 60, Set.of(), List.of(free), List.of()), shift(70));
        assertFalse(lowRel.eligible());

        MatchResult far = strategy.evaluate(student(30.7333, 76.7794, 90, Set.of(), List.of(free), List.of()), shift(0)); // Chandigarh
        assertFalse(far.eligible());
        assertTrue(far.reason().startsWith("Too far"));

        MatchResult busy = strategy.evaluate(student(30.34, 76.39, 90, Set.of(),
                List.of(new TimeRange(FRI_8PM.minusHours(5), FRI_8PM.minusHours(1))), List.of()), shift(0));
        assertFalse(busy.eligible());
        assertEquals("Outside your availability", busy.reason());
    }

    @Test
    void unknownLocationAndAvailabilityAreNeutral() {
        MatchResult r = new WeightedMatchingStrategy().evaluate(student(null, null, 79, Set.of(), List.of(), List.of()), shift(0));
        assertTrue(r.eligible());
        assertNull(r.distanceKm());
        assertEquals(0.5, r.availability(), 1e-9);
        assertEquals(0.5, r.distanceScore(), 1e-9);
    }

    // ---------- QR tokens ----------

    private final QrTokenCodec qr = new QrTokenCodec("a-very-secret-key-for-tests".getBytes(StandardCharsets.UTF_8), 15);

    @Test
    void qrTokenValidOnlyForShortTime() {
        Instant t0 = Instant.parse("2026-11-20T14:30:00Z");
        String token = qr.token(42, qr.window(t0));

        assertEquals(Optional.of(42L), qr.verifyToken(token, t0, 1));
        assertEquals(Optional.of(42L), qr.verifyToken(token, t0.plusSeconds(15), 1)); // grace window
        assertEquals(Optional.empty(), qr.verifyToken(token, t0.plusSeconds(45), 1)); // screenshot too old
        assertEquals(Optional.empty(), qr.verifyToken(token, t0.minusSeconds(30), 1)); // from the future
    }

    @Test
    void qrTokenCannotBeForged() {
        Instant t0 = Instant.parse("2026-11-20T14:30:00Z");
        String token = qr.token(42, qr.window(t0));
        String otherShift = token.replace("SM1.42.", "SM1.43.");
        assertEquals(Optional.empty(), qr.verifyToken(otherShift, t0, 1));
        assertEquals(Optional.empty(), qr.verifyToken("garbage", t0, 1));
        assertEquals(Optional.empty(), qr.verifyToken(null, t0, 1));

        QrTokenCodec otherSecret = new QrTokenCodec("another-secret-key-123456".getBytes(StandardCharsets.UTF_8), 15);
        assertEquals(Optional.empty(), otherSecret.verifyToken(token, t0, 1));
    }

    @Test
    void manualCodeWorks() {
        Instant t0 = Instant.parse("2026-11-20T14:30:07Z");
        String code = qr.code(7, qr.window(t0));
        assertEquals(6, code.length());
        assertTrue(qr.verifyCode(7, code, t0, 1));
        assertTrue(qr.verifyCode(7, code, t0.plusSeconds(15), 1));
        assertFalse(qr.verifyCode(7, code, t0.plusSeconds(60), 1));
        assertFalse(qr.verifyCode(8, code, t0, 1)); // code belongs to shift 7 only
        assertFalse(qr.verifyCode(7, "12ab56", t0, 1));
        assertEquals(8, qr.secondsLeft(t0));
    }

    // ---------- Razorpay ----------

    @Test
    void razorpaySignatureMatchesReferenceValue() {
        // Reference value computed independently with Python's hmac module
        String expected = "90511c59f2aa7699da2a34ba3a75734d33a8a58fb5d02eedd9bda84fe5f42f99";
        assertEquals(expected, RazorpaySignature.sign("order_ABC123", "pay_XYZ789", "test_secret_123"));
        assertTrue(RazorpaySignature.verify("order_ABC123", "pay_XYZ789", expected, "test_secret_123"));
        assertFalse(RazorpaySignature.verify("order_ABC123", "pay_OTHER", expected, "test_secret_123"));
        assertNotEquals(expected, RazorpaySignature.sign("order_ABC123", "pay_XYZ789", "wrong"));
    }
}
