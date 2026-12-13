package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import com.shiftmate.core.MatchingStrategy.MatchResult;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Payment;
import com.shiftmate.domain.PaymentStatus;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.domain.Student;
import com.shiftmate.dto.Responses.ApplicationDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.PaymentRepository;
import com.shiftmate.repository.RatingRepository;
import com.shiftmate.repository.ShiftRepository;
import com.shiftmate.repository.StudentRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Everything that happens to an application: apply, withdraw, accept/reject,
 * instant booking, auto-fill, cancellation and replacement offers.
 */
@Service
public class ApplicationService {

    private final ApplicationRepository applications;
    private final ShiftRepository shifts;
    private final StudentRepository students;
    private final PaymentRepository payments;
    private final RatingRepository ratings;
    private final MatchingService matching;
    private final PaymentService paymentService;
    private final ReplacementService replacement;
    private final NotificationService notifications;
    private final AppProperties props;
    private final EntityManager em;

    public ApplicationService(ApplicationRepository applications, ShiftRepository shifts, StudentRepository students,
                              PaymentRepository payments, RatingRepository ratings, MatchingService matching,
                              PaymentService paymentService, ReplacementService replacement,
                              NotificationService notifications, AppProperties props, EntityManager em) {
        this.applications = applications;
        this.shifts = shifts;
        this.students = students;
        this.payments = payments;
        this.ratings = ratings;
        this.matching = matching;
        this.paymentService = paymentService;
        this.replacement = replacement;
        this.notifications = notifications;
        this.props = props;
        this.em = em;
    }

    // ------------------------------------------------------------------ student actions

    @Transactional
    public ApplicationDto apply(Long studentId, Long shiftId) {
        Student student = students.findById(studentId).orElseThrow(() -> ApiException.notFound("Student not found"));
        Shift shift = shifts.findById(shiftId).orElseThrow(() -> ApiException.notFound("Shift not found"));
        LocalDateTime now = LocalDateTime.now();
        if (shift.getStatus() != ShiftStatus.OPEN || !shift.getStartAt().isAfter(now)) {
            throw ApiException.badRequest("This shift is no longer taking applications");
        }

        Application app = applications.findByShiftIdAndStudentId(shiftId, studentId).orElse(null);
        if (app != null) {
            if (app.getStatus() == ApplicationStatus.OFFERED) {
                throw ApiException.badRequest("You already have an offer for this shift. Accept it from My Shifts.");
            }
            if (!app.getStatus().canMoveTo(ApplicationStatus.APPLIED)) {
                throw ApiException.conflict("You have already applied to this shift");
            }
        }

        // Applying means "I'm free then", so availability counts as 100% here
        MatchResult match = matching.evaluate(student, shift, true);
        if (!match.eligible()) {
            throw ApiException.badRequest(match.reason());
        }

        if (app == null) {
            app = new Application(shift, student);
        } else {
            app.moveTo(ApplicationStatus.APPLIED);
        }
        app.setMatchScore(match.score());
        app.setAppliedAt(now);
        app.setDecidedAt(null);
        app.setOfferExpiresAt(null);
        app = applications.save(app);

        boolean booked = false;
        if (shift.isInstantBook() && match.score() >= props.matching().instantBookMinScore() && !shift.isFull()) {
            booked = claimSlot(shift);
            if (booked) {
                markAccepted(app, now, true);
            }
        }
        if (!booked) {
            String extra = shift.isFull() ? " The shift is full, so they are on the waitlist." : "";
            notifications.notify(shift.getBusiness(), NotificationType.APPLICATION_RECEIVED,
                    "New applicant: " + student.getName(),
                    student.getName() + " applied for \"" + shift.getTitle() + "\" (" + match.score()
                            + "% match, reliability " + student.getReliabilityScore() + ")." + extra,
                    "/business/shifts/" + shift.getId(), false);
        }
        return toStudentDto(app);
    }

    @Transactional
    public ApplicationDto withdraw(Long studentId, Long applicationId) {
        Application app = loadForStudent(studentId, applicationId);
        if (app.getStatus() != ApplicationStatus.APPLIED) {
            throw ApiException.badRequest("Only pending applications can be withdrawn");
        }
        app.moveTo(ApplicationStatus.WITHDRAWN);
        app.setDecidedAt(LocalDateTime.now());
        return toStudentDto(app);
    }

    @Transactional
    public ApplicationDto cancelBooking(Long studentId, Long applicationId) {
        Application app = loadForStudent(studentId, applicationId);
        if (app.getStatus() != ApplicationStatus.ACCEPTED) {
            throw ApiException.badRequest("Only upcoming booked shifts can be cancelled");
        }
        Shift shift = app.getShift();
        LocalDateTime now = LocalDateTime.now();
        if (!shift.getStartAt().isAfter(now)) {
            throw ApiException.badRequest("This shift has already started. Please contact the business directly.");
        }
        boolean late = Duration.between(now, shift.getStartAt()).toHours() < props.matching().lateCancelHours();
        app.moveTo(ApplicationStatus.CANCELLED);
        app.setCancelledAt(now);
        app.setLateCancellation(late);

        Student student = app.getStudent();
        if (late) {
            student.setLateCancellations(student.getLateCancellations() + 1);
            student.recomputeReliability();
        }
        paymentService.refundFor(app);
        releaseSlot(shift);

        notifications.notify(shift.getBusiness(), NotificationType.CANCELLED_BY_STUDENT,
                student.getName() + " cancelled",
                student.getName() + " cancelled \"" + shift.getTitle() + "\" on " + Fmt.when(shift.getStartAt()) + ". "
                        + (shift.isAutoReplace() ? "We're finding a replacement automatically." : "The slot is open again."),
                "/business/shifts/" + shift.getId(), true);

        if (shift.isAutoReplace()) {
            replacement.fillVacancies(shift.getId(), 1);
        }
        return toStudentDto(app);
    }

    @Transactional
    public ApplicationDto respondToOffer(Long studentId, Long applicationId, boolean accept) {
        Application app = loadForStudent(studentId, applicationId);
        if (app.getStatus() != ApplicationStatus.OFFERED) {
            throw ApiException.badRequest("This offer is no longer available");
        }
        Shift shift = app.getShift();
        LocalDateTime now = LocalDateTime.now();

        if (app.getOfferExpiresAt() != null && app.getOfferExpiresAt().isBefore(now)) {
            app.moveTo(ApplicationStatus.OFFER_EXPIRED);
            replacement.fillVacancies(shift.getId(), 1);
            return toStudentDto(app);
        }
        if (!accept) {
            app.moveTo(ApplicationStatus.OFFER_DECLINED);
            app.setDecidedAt(now);
            replacement.fillVacancies(shift.getId(), 1);
            return toStudentDto(app);
        }
        if (matching.hasClash(app.getStudent(), shift)) {
            throw ApiException.badRequest("You're already booked for another shift at this time");
        }
        if (!claimSlot(shift)) {
            app.moveTo(ApplicationStatus.OFFER_EXPIRED); // someone else was faster
            return toStudentDto(app);
        }
        markAccepted(app, now, false);
        notifications.notify(shift.getBusiness(), NotificationType.OFFER_TAKEN,
                "Replacement found: " + app.getStudent().getName(),
                app.getStudent().getName() + " accepted the open slot for \"" + shift.getTitle() + "\".",
                "/business/shifts/" + shift.getId(), true);
        return toStudentDto(app);
    }

    @Transactional(readOnly = true)
    public List<ApplicationDto> forStudent(Long studentId) {
        return applications.findForStudent(studentId).stream().map(this::toStudentDto).toList();
    }

    // ------------------------------------------------------------------ business actions

    @Transactional
    public ApplicationDto accept(Long businessId, Long applicationId) {
        Application app = loadForBusiness(businessId, applicationId);
        if (app.getStatus() != ApplicationStatus.APPLIED) {
            throw ApiException.badRequest("Only pending applications can be accepted");
        }
        Shift shift = app.getShift();
        if (shift.getStatus() != ShiftStatus.OPEN) {
            throw ApiException.badRequest("This shift is no longer open");
        }
        if (matching.hasClash(app.getStudent(), shift)) {
            throw ApiException.badRequest(app.getStudent().getName() + " is already booked for another shift at this time");
        }
        if (!claimSlot(shift)) {
            throw ApiException.conflict("All slots for this shift are already filled");
        }
        markAccepted(app, LocalDateTime.now(), false);
        return toBusinessDto(app, null);
    }

    @Transactional
    public ApplicationDto reject(Long businessId, Long applicationId) {
        Application app = loadForBusiness(businessId, applicationId);
        if (app.getStatus() != ApplicationStatus.APPLIED) {
            throw ApiException.badRequest("Only pending applications can be declined");
        }
        app.moveTo(ApplicationStatus.REJECTED);
        app.setDecidedAt(LocalDateTime.now());
        Shift shift = app.getShift();
        notifications.notify(app.getStudent(), NotificationType.REJECTED, "Not selected this time",
                shift.getBusiness().getBusinessName() + " went with other students for \"" + shift.getTitle()
                        + "\". Keep applying!", "/student/shifts", false);
        return toBusinessDto(app, null);
    }

    /** Books the best-matching applicants until the shift is full. Returns how many were booked. */
    @Transactional
    public int autoFill(Long businessId, Long shiftId) {
        Shift shift = shifts.findById(shiftId).orElseThrow(() -> ApiException.notFound("Shift not found"));
        if (!shift.getBusiness().getId().equals(businessId)) {
            throw ApiException.forbidden("This shift belongs to another business");
        }
        if (shift.getStatus() != ShiftStatus.OPEN) {
            throw ApiException.badRequest("This shift is no longer open");
        }
        record Scored(Application app, MatchResult match) {
        }
        List<Scored> ranked = applications.findByShiftIdOrderByMatchScoreDesc(shiftId).stream()
                .filter(a -> a.getStatus() == ApplicationStatus.APPLIED)
                .map(a -> new Scored(a, matching.evaluate(a.getStudent(), shift, true)))
                .filter(s -> s.match().eligible())
                .sorted(Comparator.comparingInt((Scored s) -> s.match().score()).reversed())
                .toList();
        LocalDateTime now = LocalDateTime.now();
        int booked = 0;
        for (Scored s : ranked) {
            if (shift.isFull() || !claimSlot(shift)) {
                break;
            }
            s.app().setMatchScore(s.match().score());
            markAccepted(s.app(), now, false);
            booked++;
        }
        return booked;
    }

    // ------------------------------------------------------------------ helpers

    private void markAccepted(Application app, LocalDateTime now, boolean instant) {
        app.moveTo(ApplicationStatus.ACCEPTED);
        app.setDecidedAt(now);
        app.setOfferExpiresAt(null);
        paymentService.createFor(app);
        Shift shift = app.getShift();
        notifications.notify(app.getStudent(), NotificationType.ACCEPTED, "You're booked: " + shift.getTitle(),
                shift.getBusiness().getBusinessName() + " - " + Fmt.when(shift.getStartAt()) + " - "
                        + Fmt.inr(shift.getPay()) + ". Scan the QR code at the venue to check in.",
                "/student/my-shifts", true);
        if (instant) {
            notifications.notify(shift.getBusiness(), NotificationType.ACCEPTED,
                    "Instant booking: " + app.getStudent().getName(),
                    app.getStudent().getName() + " was booked instantly for \"" + shift.getTitle() + "\" ("
                            + app.getMatchScore() + "% match).",
                    "/business/shifts/" + shift.getId(), false);
        }
    }

    /** Atomic "take a slot" in the database; refreshes the entity so filledCount is current. */
    private boolean claimSlot(Shift shift) {
        int updated = shifts.claimSlot(shift.getId(), ShiftStatus.OPEN);
        if (updated == 1) {
            em.refresh(shift);
            return true;
        }
        return false;
    }

    private void releaseSlot(Shift shift) {
        shifts.releaseSlot(shift.getId());
        em.refresh(shift);
    }

    private Application loadForStudent(Long studentId, Long applicationId) {
        Application app = applications.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application not found"));
        if (!app.getStudent().getId().equals(studentId)) {
            throw ApiException.forbidden("This is not your application");
        }
        return app;
    }

    private Application loadForBusiness(Long businessId, Long applicationId) {
        Application app = applications.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application not found"));
        if (!app.getShift().getBusiness().getId().equals(businessId)) {
            throw ApiException.forbidden("This application is for another business's shift");
        }
        return app;
    }

    public ApplicationDto toStudentDto(Application a) {
        PaymentStatus ps = payments.findForApplication(a.getId()).map(Payment::getStatus).orElse(null);
        boolean rated = a.getStatus() == ApplicationStatus.COMPLETED
                && ratings.alreadyRated(a.getId(), a.getStudent().getId());
        return Mapper.application(a, null, ps, rated, false);
    }

    public ApplicationDto toBusinessDto(Application a, MatchResult match) {
        PaymentStatus ps = payments.findForApplication(a.getId()).map(Payment::getStatus).orElse(null);
        boolean rated = a.getStatus() == ApplicationStatus.COMPLETED
                && ratings.alreadyRated(a.getId(), a.getShift().getBusiness().getId());
        return Mapper.application(a, match, ps, rated, Mapper.phoneVisible(a.getStatus()));
    }
}
