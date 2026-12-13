package com.shiftmate.core;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A half-open time interval [start, end). Night shifts can cross midnight,
 * so we always work with full date-times rather than times of day.
 */
public record TimeRange(LocalDateTime start, LocalDateTime end) {

    public TimeRange {
        if (start == null || end == null) {
            throw new IllegalArgumentException("start and end are required");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }

    public long minutes() {
        return Duration.between(start, end).toMinutes();
    }

    public boolean overlaps(TimeRange other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    /**
     * Fraction (0..1) of this range that is covered by the given windows.
     * Overlapping windows are merged first so nothing is counted twice.
     */
    public double coveredBy(List<TimeRange> windows) {
        if (windows == null || windows.isEmpty()) {
            return 0.0;
        }
        List<TimeRange> sorted = new ArrayList<>(windows);
        sorted.sort(Comparator.comparing(TimeRange::start));

        long covered = 0;
        LocalDateTime curStart = null;
        LocalDateTime curEnd = null;
        for (TimeRange w : sorted) {
            if (curStart == null) {
                curStart = w.start;
                curEnd = w.end;
            } else if (!w.start.isAfter(curEnd)) {
                if (w.end.isAfter(curEnd)) {
                    curEnd = w.end;
                }
            } else {
                covered += overlapMinutes(curStart, curEnd);
                curStart = w.start;
                curEnd = w.end;
            }
        }
        covered += overlapMinutes(curStart, curEnd);
        return Math.min(1.0, covered / (double) minutes());
    }

    private long overlapMinutes(LocalDateTime s, LocalDateTime e) {
        LocalDateTime from = s.isAfter(start) ? s : start;
        LocalDateTime to = e.isBefore(end) ? e : end;
        return to.isAfter(from) ? Duration.between(from, to).toMinutes() : 0;
    }
}
