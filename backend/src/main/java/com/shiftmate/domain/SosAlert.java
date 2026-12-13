package com.shiftmate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Raised when a student presses the SOS button during a shift. */
@Entity
@Table(name = "sos_alerts")
public class SosAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne
    @JoinColumn(name = "application_id")
    private Application application;

    private Double lat;
    private Double lng;

    @Column(length = 300)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private boolean resolved;

    private LocalDateTime resolvedAt;

    protected SosAlert() {
    }

    public SosAlert(Student student, Application application, Double lat, Double lng, String message) {
        this.student = student;
        this.application = application;
        this.lat = lat;
        this.lng = lng;
        this.message = message;
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public Application getApplication() {
        return application;
    }

    public Double getLat() {
        return lat;
    }

    public Double getLng() {
        return lng;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void resolve() {
        this.resolved = true;
        this.resolvedAt = LocalDateTime.now();
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}
