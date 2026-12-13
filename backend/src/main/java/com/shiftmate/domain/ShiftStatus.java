package com.shiftmate.domain;

/**
 * Shift lifecycle (a small state machine):
 *
 *   OPEN ──start time──> IN_PROGRESS ──end time──> COMPLETED
 *     └──business cancels──> CANCELLED
 *
 * "Full" is not a separate state: a shift is full when filledCount == slots.
 * Keeping it derived avoids the status and the counter ever disagreeing.
 */
public enum ShiftStatus {
    OPEN, IN_PROGRESS, COMPLETED, CANCELLED;

    public boolean canMoveTo(ShiftStatus next) {
        return switch (this) {
            case OPEN -> next == IN_PROGRESS || next == CANCELLED;
            case IN_PROGRESS -> next == COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
