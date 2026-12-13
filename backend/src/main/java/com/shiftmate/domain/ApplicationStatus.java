package com.shiftmate.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a student's application / booking for one shift.
 *
 *   APPLIED ──business accepts / instant book──> ACCEPTED ──QR scan──> CHECKED_IN ──QR scan──> COMPLETED
 *      │                                            │
 *      ├─> REJECTED, WITHDRAWN                      ├─> CANCELLED (student cancels / shift cancelled)
 *      └─> OFFERED (auto-replacement)               └─> NO_SHOW (never checked in)
 *
 *   OFFERED ──student accepts──> ACCEPTED,  or  OFFER_DECLINED / OFFER_EXPIRED
 */
public enum ApplicationStatus {
    APPLIED, OFFERED, ACCEPTED, CHECKED_IN, COMPLETED,
    REJECTED, WITHDRAWN, CANCELLED, NO_SHOW, OFFER_DECLINED, OFFER_EXPIRED;

    /** Statuses that mean the student is booked and must turn up. */
    public static final Set<ApplicationStatus> BOOKED = EnumSet.of(ACCEPTED, CHECKED_IN);

    public boolean canMoveTo(ApplicationStatus next) {
        return switch (this) {
            case APPLIED -> next == ACCEPTED || next == REJECTED || next == WITHDRAWN
                    || next == OFFERED || next == CANCELLED;
            case OFFERED -> next == ACCEPTED || next == OFFER_DECLINED || next == OFFER_EXPIRED || next == CANCELLED;
            case ACCEPTED -> next == CHECKED_IN || next == CANCELLED || next == NO_SHOW;
            case CHECKED_IN -> next == COMPLETED;
            case WITHDRAWN, OFFER_DECLINED, OFFER_EXPIRED -> next == APPLIED || next == OFFERED;
            case COMPLETED, REJECTED, CANCELLED, NO_SHOW -> false;
        };
    }
}
