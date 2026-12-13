package com.shiftmate.dto;

import com.shiftmate.domain.BusinessType;
import com.shiftmate.domain.JobRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

/** Request bodies sent by the frontend. Validation errors become 400 responses. */
public final class Requests {

    private Requests() {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {
    }

    public record RegisterStudentRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 6, max = 72) String password,
            @Size(max = 20) String phone,
            @Size(max = 150) String college,
            @Size(max = 100) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone) {
    }

    public record RegisterBusinessRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 6, max = 72) String password,
            @Size(max = 20) String phone,
            @NotBlank @Size(max = 150) String businessName,
            @NotNull BusinessType businessType,
            @NotBlank @Size(max = 300) String address,
            @NotNull Double lat,
            @NotNull Double lng) {
    }

    public record UpdateStudentProfileRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 20) String phone,
            @Size(max = 150) String college,
            Double homeLat,
            Double homeLng,
            @DecimalMin("1") @DecimalMax("50") Double maxTravelKm,
            Set<JobRole> preferredRoles,
            @Size(max = 100) String emergencyContactName,
            @Size(max = 20) String emergencyContactPhone) {
    }

    public record UpdateBusinessProfileRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 20) String phone,
            @NotBlank @Size(max = 150) String businessName,
            @NotNull BusinessType businessType,
            @NotBlank @Size(max = 300) String address,
            @NotNull Double lat,
            @NotNull Double lng) {
    }

    public record AvailabilityRequest(
            @NotNull LocalDateTime startAt,
            @NotNull LocalDateTime endAt) {
    }

    public record CreateShiftRequest(
            @NotBlank @Size(max = 120) String title,
            @NotNull JobRole jobRole,
            @Size(max = 2000) String description,
            @NotNull LocalDateTime startAt,
            @NotNull LocalDateTime endAt,
            @NotNull @DecimalMin("100") @DecimalMax("100000") BigDecimal pay,
            @Min(1) @Max(50) int slots,
            @Min(0) @Max(100) int minReliability,
            boolean instantBook,
            boolean autoReplace,
            @Size(max = 300) String address,
            Double lat,
            Double lng,
            boolean confirmNoAlcoholService) {
    }

    public record OfferResponseRequest(boolean accept) {
    }

    public record CheckInRequest(
            String token,
            String code,
            Long applicationId,
            @NotNull Double lat,
            @NotNull Double lng,
            Double accuracy) {
    }

    public record PaymentVerifyRequest(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature) {
    }

    public record RatingRequest(
            @NotNull Long applicationId,
            @Min(1) @Max(5) int stars,
            @Size(max = 500) String comment) {
    }

    public record PushSubscribeRequest(
            @NotBlank @Size(max = 1000) String endpoint,
            @NotNull @Valid Keys keys) {

        public record Keys(@NotBlank String p256dh, @NotBlank String auth) {
        }
    }

    public record PushUnsubscribeRequest(@NotBlank String endpoint) {
    }

    public record SosRequest(
            Long applicationId,
            Double lat,
            Double lng,
            @Size(max = 300) String message) {
    }

    public record VerifyBusinessRequest(boolean verified) {
    }

    public record SetActiveRequest(boolean active) {
    }
}
