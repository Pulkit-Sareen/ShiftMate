package com.shiftmate.domain;

/**
 * PENDING  - student booked, business hasn't paid yet
 * FUNDED   - business paid; money is held until the shift is done
 * RELEASED - student checked out; money released to the student
 * REFUNDED - booking cancelled / no-show after funding; money returned to business
 * CANCELLED- booking cancelled before any money moved
 */
public enum PaymentStatus {
    PENDING, FUNDED, RELEASED, REFUNDED, CANCELLED
}
