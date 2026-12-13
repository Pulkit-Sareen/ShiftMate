package com.shiftmate.domain;

import com.shiftmate.core.ReliabilityCalculator;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "students")
public class Student extends User {

    @Column(length = 150)
    private String college;

    private Double homeLat;
    private Double homeLng;

    @Column(nullable = false)
    private double maxTravelKm = 10.0;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "student_preferred_roles", joinColumns = @JoinColumn(name = "student_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "job_role", length = 30)
    private Set<JobRole> preferredRoles = new HashSet<>();

    @Column(length = 100)
    private String emergencyContactName;

    @Column(length = 20)
    private String emergencyContactPhone;

    @Column(nullable = false)
    private int reliabilityScore = 79;

    private int completedShifts;
    private int noShows;
    private int lateCancellations;
    private int lateCheckIns;
    private double ratingAvg;
    private int ratingCount;

    public Student() {
        super(Role.STUDENT);
    }

    @Override
    public String displayName() {
        return getName();
    }

    public void recomputeReliability() {
        this.reliabilityScore = ReliabilityCalculator.score(new ReliabilityCalculator.Inputs(
                completedShifts, noShows, lateCancellations, lateCheckIns, ratingAvg, ratingCount));
    }

    public void addRating(int stars) {
        ratingAvg = (ratingAvg * ratingCount + stars) / (ratingCount + 1);
        ratingCount++;
    }

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }

    public Double getHomeLat() {
        return homeLat;
    }

    public void setHomeLat(Double homeLat) {
        this.homeLat = homeLat;
    }

    public Double getHomeLng() {
        return homeLng;
    }

    public void setHomeLng(Double homeLng) {
        this.homeLng = homeLng;
    }

    public double getMaxTravelKm() {
        return maxTravelKm;
    }

    public void setMaxTravelKm(double maxTravelKm) {
        this.maxTravelKm = maxTravelKm;
    }

    public Set<JobRole> getPreferredRoles() {
        return preferredRoles;
    }

    public void setPreferredRoles(Set<JobRole> preferredRoles) {
        this.preferredRoles.clear();
        if (preferredRoles != null) {
            this.preferredRoles.addAll(preferredRoles);
        }
    }

    public String getEmergencyContactName() {
        return emergencyContactName;
    }

    public void setEmergencyContactName(String emergencyContactName) {
        this.emergencyContactName = emergencyContactName;
    }

    public String getEmergencyContactPhone() {
        return emergencyContactPhone;
    }

    public void setEmergencyContactPhone(String emergencyContactPhone) {
        this.emergencyContactPhone = emergencyContactPhone;
    }

    public int getReliabilityScore() {
        return reliabilityScore;
    }

    public int getCompletedShifts() {
        return completedShifts;
    }

    public void setCompletedShifts(int completedShifts) {
        this.completedShifts = completedShifts;
    }

    public int getNoShows() {
        return noShows;
    }

    public void setNoShows(int noShows) {
        this.noShows = noShows;
    }

    public int getLateCancellations() {
        return lateCancellations;
    }

    public void setLateCancellations(int lateCancellations) {
        this.lateCancellations = lateCancellations;
    }

    public int getLateCheckIns() {
        return lateCheckIns;
    }

    public void setLateCheckIns(int lateCheckIns) {
        this.lateCheckIns = lateCheckIns;
    }

    public double getRatingAvg() {
        return ratingAvg;
    }

    public void setRatingAvg(double ratingAvg) {
        this.ratingAvg = ratingAvg;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public void setRatingCount(int ratingCount) {
        this.ratingCount = ratingCount;
    }
}
