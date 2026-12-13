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
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.hibernate.annotations.DynamicUpdate;

/**
 * A shift posted by a business.
 *
 * filledCount is only ever changed with an atomic SQL update
 * (see ShiftRepository.claimSlot), so two students can never grab the last
 * slot at the same time. @DynamicUpdate makes Hibernate write only the
 * columns that actually changed, so other updates never overwrite filledCount
 * with an old value.
 */
@Entity
@Table(name = "shifts")
@DynamicUpdate
public class Shift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "business_id")
    private Business business;

    @Column(nullable = false, length = 120)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private JobRole jobRole;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal pay;

    @Column(nullable = false)
    private int slots;

    @Column(nullable = false)
    private int filledCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShiftStatus status = ShiftStatus.OPEN;

    /** Eligible students with a good match are booked instantly, no manual approval. */
    @Column(nullable = false)
    private boolean instantBook;

    /** If a booked student cancels, automatically offer the slot to the next best student. */
    @Column(nullable = false)
    private boolean autoReplace = true;

    @Column(nullable = false)
    private int minReliability;

    @Column(length = 300)
    private String address;

    @Column(nullable = false)
    private double lat;

    @Column(nullable = false)
    private double lng;

    @Column(nullable = false)
    private int offersSent;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Shift() {
    }

    public Shift(Business business) {
        this.business = business;
    }

    public boolean isFull() {
        return filledCount >= slots;
    }

    public void moveTo(ShiftStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidTransitionException("Shift cannot go from " + status + " to " + next);
        }
        this.status = next;
    }

    public Long getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public JobRole getJobRole() {
        return jobRole;
    }

    public void setJobRole(JobRole jobRole) {
        this.jobRole = jobRole;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public void setEndAt(LocalDateTime endAt) {
        this.endAt = endAt;
    }

    public BigDecimal getPay() {
        return pay;
    }

    public void setPay(BigDecimal pay) {
        this.pay = pay;
    }

    public int getSlots() {
        return slots;
    }

    public void setSlots(int slots) {
        this.slots = slots;
    }

    public int getFilledCount() {
        return filledCount;
    }

    /** Only used when creating demo data. Live code uses ShiftRepository.claimSlot/releaseSlot. */
    public void setFilledCount(int filledCount) {
        this.filledCount = filledCount;
    }

    public ShiftStatus getStatus() {
        return status;
    }

    public boolean isInstantBook() {
        return instantBook;
    }

    public void setInstantBook(boolean instantBook) {
        this.instantBook = instantBook;
    }

    public boolean isAutoReplace() {
        return autoReplace;
    }

    public void setAutoReplace(boolean autoReplace) {
        this.autoReplace = autoReplace;
    }

    public int getMinReliability() {
        return minReliability;
    }

    public void setMinReliability(int minReliability) {
        this.minReliability = minReliability;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public double getLat() {
        return lat;
    }

    public void setLat(double lat) {
        this.lat = lat;
    }

    public double getLng() {
        return lng;
    }

    public void setLng(double lng) {
        this.lng = lng;
    }

    public int getOffersSent() {
        return offersSent;
    }

    public void setOffersSent(int offersSent) {
        this.offersSent = offersSent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
