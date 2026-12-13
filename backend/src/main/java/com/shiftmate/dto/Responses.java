package com.shiftmate.dto;

import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.BusinessType;
import com.shiftmate.domain.JobRole;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.PaymentStatus;
import com.shiftmate.domain.Role;
import com.shiftmate.domain.ShiftStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** JSON shapes returned to the frontend. Entities are never sent directly. */
public final class Responses {

    private Responses() {
    }

    public record AuthResponse(String token, MeDto me) {
    }

    public record MeDto(Long id, String name, String email, String phone, Role role,
                        StudentProfileDto student, BusinessProfileDto business) {
    }

    public record StudentProfileDto(Long id, String name, String email, String phone, String college,
                                    Double homeLat, Double homeLng, double maxTravelKm, Set<JobRole> preferredRoles,
                                    String emergencyContactName, String emergencyContactPhone,
                                    int reliabilityScore, int completedShifts, int noShows, int lateCancellations,
                                    int lateCheckIns, double ratingAvg, int ratingCount, LocalDateTime createdAt) {
    }

    public record BusinessProfileDto(Long id, String name, String email, String phone, String businessName,
                                     BusinessType businessType, String address, Double lat, Double lng,
                                     boolean verified, boolean active, double ratingAvg, int ratingCount,
                                     LocalDateTime createdAt) {
    }

    public record MatchDto(boolean eligible, int score, double availability, Double distanceKm,
                           double distanceScore, double reliability, double roleFit, String reason) {
    }

    public record ShiftDto(Long id, String title, JobRole jobRole, String description, LocalDateTime startAt,
                           LocalDateTime endAt, BigDecimal pay, int slots, int filledCount, ShiftStatus status,
                           boolean instantBook, boolean autoReplace, int minReliability, String address,
                           double lat, double lng, Long businessId, String businessName, BusinessType businessType,
                           double businessRating, int businessRatingCount, boolean businessVerified,
                           MatchDto match, Long myApplicationId, ApplicationStatus myStatus) {
    }

    public record StudentSummaryDto(Long id, String name, String college, String phone, int reliabilityScore,
                                    double ratingAvg, int ratingCount, int completedShifts, int noShows) {
    }

    public record ApplicationDto(Long id, ApplicationStatus status, int matchScore, LocalDateTime appliedAt,
                                 LocalDateTime decidedAt, LocalDateTime offerExpiresAt, LocalDateTime checkInAt,
                                 LocalDateTime checkOutAt, boolean lateCheckIn, Double checkInDistanceM,
                                 ShiftDto shift, StudentSummaryDto student, MatchDto match,
                                 PaymentStatus paymentStatus, boolean ratedByMe) {
    }

    public record BusinessShiftDetailDto(ShiftDto shift, List<ApplicationDto> applications) {
    }

    public record AutoFillDto(int booked, BusinessShiftDetailDto detail) {
    }

    public record AvailabilityDto(Long id, LocalDateTime startAt, LocalDateTime endAt) {
    }

    public record PaymentDto(Long id, Long applicationId, BigDecimal amount, PaymentStatus status,
                             String gatewayOrderId, String gatewayPaymentId, LocalDateTime createdAt,
                             LocalDateTime fundedAt, LocalDateTime releasedAt, Long shiftId, String shiftTitle,
                             LocalDateTime shiftStartAt, String studentName, String businessName,
                             ApplicationStatus applicationStatus) {
    }

    public record PaymentOrderDto(Long paymentId, String mode, String keyId, String orderId, long amountPaise,
                                  String currency, String businessName, String description) {
    }

    public record EarningsDto(BigDecimal released, BigDecimal upcoming, List<PaymentDto> payments) {
    }

    public record NotificationDto(Long id, NotificationType type, String title, String message, String link,
                                  boolean seen, LocalDateTime createdAt) {
    }

    public record RatingDto(Long id, Long applicationId, String fromName, int stars, String comment,
                            LocalDateTime createdAt, String shiftTitle) {
    }

    public record QrDto(Long shiftId, String token, String code, String imageBase64, long secondsLeft,
                        int periodSeconds) {
    }

    public record LabelCount(String label, long count) {
    }

    public record AdminStatsDto(long students, long businesses, long pendingBusinesses, long openShifts,
                                long completedShifts, long totalShifts, double fillRate, double noShowRate,
                                BigDecimal totalPaidOut, long openSos, List<LabelCount> shiftsByRole,
                                List<LabelCount> shiftsByDay) {
    }

    public record AdminUserDto(Long id, String name, String email, String phone, Role role, boolean active,
                               LocalDateTime createdAt, Integer reliabilityScore, String businessName,
                               Boolean verified) {
    }

    public record SosDto(Long id, Long applicationId, String studentName, String studentPhone,
                         String emergencyContactName, String emergencyContactPhone, String shiftTitle,
                         String businessName, String businessPhone, Double lat, Double lng, String message,
                         LocalDateTime createdAt, boolean resolved) {
    }

    public record MessageDto(String message) {
    }

    public record CountDto(long count) {
    }

    public record PublicKeyDto(String publicKey) {
    }
}
