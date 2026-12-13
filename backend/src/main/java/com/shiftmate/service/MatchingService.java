package com.shiftmate.service;

import com.shiftmate.core.MatchingStrategy;
import com.shiftmate.core.MatchingStrategy.MatchResult;
import com.shiftmate.core.MatchingStrategy.ShiftInput;
import com.shiftmate.core.MatchingStrategy.StudentInput;
import com.shiftmate.core.TimeRange;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.Student;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.AvailabilityRepository;
import com.shiftmate.repository.StudentRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Connects the database to the pure matching algorithm in com.shiftmate.core.
 * Loads a student's availability and existing bookings, turns entities into
 * the algorithm's inputs, and ranks students for a shift (or shifts for a student).
 */
@Service
public class MatchingService {

    private final MatchingStrategy strategy;
    private final AvailabilityRepository availability;
    private final ApplicationRepository applications;
    private final StudentRepository students;

    public MatchingService(MatchingStrategy strategy, AvailabilityRepository availability,
                           ApplicationRepository applications, StudentRepository students) {
        this.strategy = strategy;
        this.availability = availability;
        this.applications = applications;
        this.students = students;
    }

    /** A student's free time and current bookings, loaded once and reused for many shifts. */
    public record StudentContext(Student student, List<TimeRange> availability, Map<Long, TimeRange> bookings) {
    }

    public record Candidate(Student student, Application existing, MatchResult match) {
    }

    @Transactional(readOnly = true)
    public StudentContext context(Student s) {
        LocalDateTime now = LocalDateTime.now();
        List<TimeRange> free = availability.findByStudentIdAndEndAtAfterOrderByStartAtAsc(s.getId(), now).stream()
                .map(w -> new TimeRange(w.getStartAt(), w.getEndAt()))
                .toList();
        Map<Long, TimeRange> bookings = new HashMap<>();
        for (Application a : applications.findOpenBookings(s.getId(), ApplicationStatus.BOOKED, now)) {
            bookings.put(a.getShift().getId(), range(a.getShift()));
        }
        return new StudentContext(s, free, bookings);
    }

    /**
     * @param treatAsAvailable true when the student applied themselves (applying = "I'm free then")
     */
    public MatchResult evaluate(StudentContext ctx, Shift shift, boolean treatAsAvailable) {
        List<TimeRange> commitments = ctx.bookings().entrySet().stream()
                .filter(e -> !e.getKey().equals(shift.getId()))
                .map(Map.Entry::getValue)
                .toList();
        List<TimeRange> free = ctx.availability();
        if (treatAsAvailable) {
            free = new ArrayList<>(free);
            free.add(range(shift));
        }
        Student s = ctx.student();
        Set<String> roles = s.getPreferredRoles().stream().map(Enum::name).collect(Collectors.toSet());
        StudentInput in = new StudentInput(s.getId(), s.getHomeLat(), s.getHomeLng(), s.getMaxTravelKm(),
                s.getReliabilityScore(), roles, free, commitments);
        ShiftInput sh = new ShiftInput(shift.getId(), shift.getLat(), shift.getLng(), shift.getJobRole().name(),
                range(shift), shift.getMinReliability());
        return strategy.evaluate(in, sh);
    }

    @Transactional(readOnly = true)
    public MatchResult evaluate(Student s, Shift shift, boolean treatAsAvailable) {
        return evaluate(context(s), shift, treatAsAvailable);
    }

    /** True if the student is already booked for another shift that overlaps this one. */
    @Transactional(readOnly = true)
    public boolean hasClash(Student s, Shift shift) {
        TimeRange target = range(shift);
        return context(s).bookings().entrySet().stream()
                .anyMatch(e -> !e.getKey().equals(shift.getId()) && e.getValue().overlaps(target));
    }

    /**
     * Who should get a replacement offer? Students who applied but weren't picked
     * come first (they already said they're free), then everyone else who is eligible.
     */
    @Transactional(readOnly = true)
    public List<Candidate> replacementCandidates(Shift shift, int minScore) {
        Map<Long, Application> existing = new HashMap<>();
        for (Application a : applications.findByShiftIdOrderByMatchScoreDesc(shift.getId())) {
            existing.put(a.getStudent().getId(), a);
        }
        List<Candidate> result = new ArrayList<>();
        for (Student s : students.findByActiveTrue()) {
            Application app = existing.get(s.getId());
            boolean applied = app != null && app.getStatus() == ApplicationStatus.APPLIED;
            if (app != null && !applied) {
                continue; // already booked, declined, cancelled, rejected, etc.
            }
            MatchResult r = evaluate(context(s), shift, applied);
            if (r.eligible() && r.score() >= minScore) {
                result.add(new Candidate(s, app, r));
            }
        }
        result.sort(Comparator.comparing((Candidate c) -> c.existing() == null)
                .thenComparing(c -> -c.match().score()));
        return result;
    }

    /** Students worth telling about a brand-new shift. */
    @Transactional(readOnly = true)
    public List<Candidate> studentsToNotify(Shift shift, int minScore, int limit) {
        List<Candidate> result = new ArrayList<>();
        for (Student s : students.findByActiveTrue()) {
            MatchResult r = evaluate(context(s), shift, false);
            if (r.eligible() && r.score() >= minScore) {
                result.add(new Candidate(s, null, r));
            }
        }
        result.sort(Comparator.comparing((Candidate c) -> -c.match().score()));
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    public static TimeRange range(Shift s) {
        return new TimeRange(s.getStartAt(), s.getEndAt());
    }
}
