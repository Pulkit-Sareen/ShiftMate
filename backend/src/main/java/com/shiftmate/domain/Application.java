package com.shiftmate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * One student's relationship with one shift: application, booking,
 * check-in and check-out all live here. A student can have only one row per shift.
 */
@Entity
@Table(name = "applications",
        uniqueConstraints = @UniqueConstraint(name = "uk_application_shift_student", columnNames = {"shift_id", "student_id"}))
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "shift_id")
    private Shift shift;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status = ApplicationStatus.APPLIED;

    private int matchScore;

    @Column(nullable = false)
    private LocalDateTime appliedAt = LocalDateTime.now();

    private LocalDateTime decidedAt;
    private LocalDateTime offerExpiresAt;
    private LocalDateTime checkInAt;
    private LocalDateTime checkOutAt;
    private LocalDateTime cancelledAt;
    private Double checkInDistanceM;

    private boolean lateCheckIn;
    private boolean lateCancellation;
    private boolean autoCompleted;
    private boolean reminderSent;

    protected Application() {
    }

    public Application(Shift shift, Student student) {
        this.shift = shift;
        this.student = student;
    }

    public void moveTo(ApplicationStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidTransitionException("Application cannot go from " + status + " to " + next);
        }
        this.status = next;
    }

    public Long getId() {
        return id;
    }

    public Shift getShift() {
        return shift;
    }

    public Student getStudent() {
        return student;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    /** Only for demo data; normal code goes through moveTo(). */
    public void forceStatus(ApplicationStatus status) {
        this.status = status;
    }

    public int getMatchScore() {
        return matchScore;
    }

    public void setMatchScore(int matchScore) {
        this.matchScore = matchScore;
    }

    public LocalDateTime getAppliedAt() {
        return appliedAt;
    }

    public void setAppliedAt(LocalDateTime appliedAt) {
        this.appliedAt = appliedAt;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(LocalDateTime decidedAt) {
        this.decidedAt = decidedAt;
    }

    public LocalDateTime getOfferExpiresAt() {
        return offerExpiresAt;
    }

    public void setOfferExpiresAt(LocalDateTime offerExpiresAt) {
        this.offerExpiresAt = offerExpiresAt;
    }

    public LocalDateTime getCheckInAt() {
        return checkInAt;
    }

    public void setCheckInAt(LocalDateTime checkInAt) {
        this.checkInAt = checkInAt;
    }

    public LocalDateTime getCheckOutAt() {
        return checkOutAt;
    }

    public void setCheckOutAt(LocalDateTime checkOutAt) {
        this.checkOutAt = checkOutAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public Double getCheckInDistanceM() {
        return checkInDistanceM;
    }

    public void setCheckInDistanceM(Double checkInDistanceM) {
        this.checkInDistanceM = checkInDistanceM;
    }

    public boolean isLateCheckIn() {
        return lateCheckIn;
    }

    public void setLateCheckIn(boolean lateCheckIn) {
        this.lateCheckIn = lateCheckIn;
    }

    public boolean isLateCancellation() {
        return lateCancellation;
    }

    public void setLateCancellation(boolean lateCancellation) {
        this.lateCancellation = lateCancellation;
    }

    public boolean isAutoCompleted() {
        return autoCompleted;
    }

    public void setAutoCompleted(boolean autoCompleted) {
        this.autoCompleted = autoCompleted;
    }

    public boolean isReminderSent() {
        return reminderSent;
    }

    public void setReminderSent(boolean reminderSent) {
        this.reminderSent = reminderSent;
    }
}
