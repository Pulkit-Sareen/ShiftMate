package com.shiftmate.service;

import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.domain.Student;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.ShiftRepository;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Time-based rules that run every minute in the background:
 * expire replacement offers, send reminders, start/finish shifts,
 * mark no-shows and auto-complete forgotten check-outs.
 */
@Service
public class LifecycleService {

    private static final int NO_SHOW_GRACE_MINUTES = 30;
    private static final int AUTO_COMPLETE_AFTER_HOURS = 2;

    private final ShiftRepository shifts;
    private final ApplicationRepository applications;
    private final ReplacementService replacement;
    private final PaymentService payments;
    private final NotificationService notifications;

    public LifecycleService(ShiftRepository shifts, ApplicationRepository applications, ReplacementService replacement,
                            PaymentService payments, NotificationService notifications) {
        this.shifts = shifts;
        this.applications = applications;
        this.replacement = replacement;
        this.payments = payments;
        this.notifications = notifications;
    }

    @Transactional
    public void expireOffers() {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, Integer> expiredPerShift = new LinkedHashMap<>();
        for (Application a : applications.findByStatusAndOfferExpiresAtBefore(ApplicationStatus.OFFERED, now)) {
            a.moveTo(ApplicationStatus.OFFER_EXPIRED);
            expiredPerShift.merge(a.getShift().getId(), 1, Integer::sum);
        }
        expiredPerShift.forEach(replacement::fillVacancies); // ask the next student(s)
    }

    @Transactional
    public void sendReminders() {
        LocalDateTime now = LocalDateTime.now();
        for (Application a : applications.findNeedingReminder(ApplicationStatus.ACCEPTED, now, now.plusHours(2))) {
            Shift s = a.getShift();
            a.setReminderSent(true);
            notifications.notify(a.getStudent(), NotificationType.REMINDER, "Starts at " + Fmt.time(s.getStartAt())
                            + ": " + s.getTitle(),
                    "Your shift at " + s.getBusiness().getBusinessName() + " starts soon. Scan the QR code at the venue to check in.",
                    "/student/my-shifts", true);
        }
    }

    @Transactional
    public void startShifts() {
        LocalDateTime now = LocalDateTime.now();
        for (Shift s : shifts.findByStatusAndStartAtLessThanEqual(ShiftStatus.OPEN, now)) {
            s.moveTo(ShiftStatus.IN_PROGRESS);
            for (Application a : applications.findByShiftIdOrderByMatchScoreDesc(s.getId())) {
                if (a.getStatus() == ApplicationStatus.APPLIED) {
                    a.moveTo(ApplicationStatus.REJECTED);
                } else if (a.getStatus() == ApplicationStatus.OFFERED) {
                    a.moveTo(ApplicationStatus.OFFER_EXPIRED);
                }
            }
            if (s.getFilledCount() < s.getSlots()) {
                notifications.notify(s.getBusiness(), NotificationType.REMINDER, "Shift started short-staffed",
                        "\"" + s.getTitle() + "\" started with " + s.getFilledCount() + " of " + s.getSlots()
                                + " students.", "/business/shifts/" + s.getId(), false);
            }
        }
    }

    @Transactional
    public void markNoShows() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(NO_SHOW_GRACE_MINUTES);
        for (Application a : applications.findByStatusAndShiftEndedBefore(ApplicationStatus.ACCEPTED, cutoff)) {
            a.moveTo(ApplicationStatus.NO_SHOW);
            Student st = a.getStudent();
            st.setNoShows(st.getNoShows() + 1);
            st.recomputeReliability();
            payments.refundFor(a);
            notifications.notify(st, NotificationType.NO_SHOW, "Marked as no-show",
                    "You didn't check in for \"" + a.getShift().getTitle() + "\". This lowers your reliability score.",
                    "/student/my-shifts", true);
            notifications.notify(a.getShift().getBusiness(), NotificationType.NO_SHOW, st.getName() + " didn't show up",
                    st.getName() + " never checked in for \"" + a.getShift().getTitle() + "\". Any payment was refunded.",
                    "/business/shifts/" + a.getShift().getId(), false);
        }
    }

    @Transactional
    public void autoComplete() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(AUTO_COMPLETE_AFTER_HOURS);
        for (Application a : applications.findByStatusAndShiftEndedBefore(ApplicationStatus.CHECKED_IN, cutoff)) {
            a.moveTo(ApplicationStatus.COMPLETED);
            a.setCheckOutAt(a.getShift().getEndAt());
            a.setAutoCompleted(true);
            Student st = a.getStudent();
            st.setCompletedShifts(st.getCompletedShifts() + 1);
            st.recomputeReliability();
            payments.releaseFor(a);
            notifications.notify(st, NotificationType.CHECKED_OUT, "Shift closed",
                    "You forgot to check out of \"" + a.getShift().getTitle() + "\", so we closed it at the scheduled end time.",
                    "/student/my-shifts", false);
        }
        for (Shift s : shifts.findByStatusAndEndAtBefore(ShiftStatus.IN_PROGRESS, cutoff)) {
            s.moveTo(ShiftStatus.COMPLETED);
        }
    }
}
