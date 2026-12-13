package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.ShiftRepository;
import com.shiftmate.service.MatchingService.Candidate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Auto-replacement. When a booked student cancels, the free slot is offered
 * to the next best student. They get a time-limited offer (default 15 min)
 * by push notification + email. If they decline or the offer expires, the
 * next student is asked, and so on.
 */
@Service
public class ReplacementService {

    private static final int MIN_SCORE_FOR_OFFER = 50;

    private final ShiftRepository shifts;
    private final ApplicationRepository applications;
    private final MatchingService matching;
    private final NotificationService notifications;
    private final AppProperties props;

    public ReplacementService(ShiftRepository shifts, ApplicationRepository applications, MatchingService matching,
                              NotificationService notifications, AppProperties props) {
        this.shifts = shifts;
        this.applications = applications;
        this.matching = matching;
        this.notifications = notifications;
        this.props = props;
    }

    /**
     * Offers up to {@code wanted} freed slots to the best available students.
     * Only slots that were freed are offered, so a shift that was never full
     * doesn't suddenly send offers for every empty place.
     *
     * @return how many offers were sent
     */
    @Transactional
    public int fillVacancies(Long shiftId, int wanted) {
        Shift shift = shifts.findById(shiftId).orElse(null);
        if (shift == null || shift.getStatus() != ShiftStatus.OPEN || !shift.isAutoReplace()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        if (!shift.getStartAt().isAfter(now.plusMinutes(10))) {
            return 0; // too close to the start to ask anyone
        }
        int activeOffers = (int) applications.countActiveOffers(shiftId, ApplicationStatus.OFFERED, now);
        int vacancies = shift.getSlots() - shift.getFilledCount() - activeOffers;
        int budget = props.matching().maxOffersPerShift() - shift.getOffersSent();
        int toSend = Math.min(wanted, Math.min(vacancies, budget));
        if (toSend <= 0) {
            return 0;
        }

        List<Candidate> candidates = matching.replacementCandidates(shift, MIN_SCORE_FOR_OFFER);
        LocalDateTime expires = now.plusMinutes(props.matching().offerMinutes());
        if (expires.isAfter(shift.getStartAt())) {
            expires = shift.getStartAt();
        }

        int sent = 0;
        for (Candidate c : candidates) {
            if (sent >= toSend) {
                break;
            }
            // New rows start as APPLIED, existing ones are APPLIED too, so both can move to OFFERED
            Application app = c.existing() != null ? c.existing() : new Application(shift, c.student());
            app.moveTo(ApplicationStatus.OFFERED);
            app.setMatchScore(c.match().score());
            app.setOfferExpiresAt(expires);
            app.setDecidedAt(now);
            applications.save(app);
            sent++;

            notifications.notify(c.student(), NotificationType.OFFER,
                    "Shift offer: " + shift.getTitle(),
                    shift.getBusiness().getBusinessName() + " needs someone on " + Fmt.when(shift.getStartAt())
                            + " for " + Fmt.inr(shift.getPay()) + ". You're a " + c.match().score()
                            + "% match. Accept by " + Fmt.time(expires) + ".",
                    "/student/my-shifts", true);
        }
        shift.setOffersSent(shift.getOffersSent() + sent);
        return sent;
    }
}
