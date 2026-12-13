package com.shiftmate.service;

import com.shiftmate.core.MatchingStrategy.MatchResult;
import com.shiftmate.domain.Admin;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.AvailabilityWindow;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.Notification;
import com.shiftmate.domain.Payment;
import com.shiftmate.domain.PaymentStatus;
import com.shiftmate.domain.Rating;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.SosAlert;
import com.shiftmate.domain.Student;
import com.shiftmate.domain.User;
import com.shiftmate.dto.Responses.AdminUserDto;
import com.shiftmate.dto.Responses.ApplicationDto;
import com.shiftmate.dto.Responses.AvailabilityDto;
import com.shiftmate.dto.Responses.BusinessProfileDto;
import com.shiftmate.dto.Responses.MatchDto;
import com.shiftmate.dto.Responses.MeDto;
import com.shiftmate.dto.Responses.NotificationDto;
import com.shiftmate.dto.Responses.PaymentDto;
import com.shiftmate.dto.Responses.RatingDto;
import com.shiftmate.dto.Responses.ShiftDto;
import com.shiftmate.dto.Responses.SosDto;
import com.shiftmate.dto.Responses.StudentProfileDto;
import com.shiftmate.dto.Responses.StudentSummaryDto;

/** Converts entities to the JSON records in Responses. */
public final class Mapper {

    private Mapper() {
    }

    public static MatchDto match(MatchResult r) {
        if (r == null) {
            return null;
        }
        return new MatchDto(r.eligible(), r.score(), r.availability(), r.distanceKm(), r.distanceScore(),
                r.reliability(), r.roleFit(), r.reason());
    }

    public static ShiftDto shift(Shift s) {
        return shift(s, null, null);
    }

    public static ShiftDto shift(Shift s, MatchResult match, Application mine) {
        Business b = s.getBusiness();
        return new ShiftDto(s.getId(), s.getTitle(), s.getJobRole(), s.getDescription(), s.getStartAt(),
                s.getEndAt(), s.getPay(), s.getSlots(), s.getFilledCount(), s.getStatus(), s.isInstantBook(),
                s.isAutoReplace(), s.getMinReliability(), s.getAddress(), s.getLat(), s.getLng(), b.getId(),
                b.getBusinessName(), b.getBusinessType(), round1(b.getRatingAvg()), b.getRatingCount(),
                b.isVerified(), match(match), mine == null ? null : mine.getId(),
                mine == null ? null : mine.getStatus());
    }

    public static StudentSummaryDto studentSummary(Student st, boolean includePhone) {
        return new StudentSummaryDto(st.getId(), st.getName(), st.getCollege(), includePhone ? st.getPhone() : null,
                st.getReliabilityScore(), round1(st.getRatingAvg()), st.getRatingCount(), st.getCompletedShifts(),
                st.getNoShows());
    }

    public static ApplicationDto application(Application a, MatchResult match, PaymentStatus paymentStatus,
                                             boolean ratedByMe, boolean includePhone) {
        return new ApplicationDto(a.getId(), a.getStatus(), a.getMatchScore(), a.getAppliedAt(), a.getDecidedAt(),
                a.getOfferExpiresAt(), a.getCheckInAt(), a.getCheckOutAt(), a.isLateCheckIn(),
                a.getCheckInDistanceM(), shift(a.getShift()), studentSummary(a.getStudent(), includePhone),
                match(match), paymentStatus, ratedByMe);
    }

    public static boolean phoneVisible(ApplicationStatus status) {
        return status == ApplicationStatus.ACCEPTED || status == ApplicationStatus.CHECKED_IN
                || status == ApplicationStatus.COMPLETED;
    }

    public static StudentProfileDto studentProfile(Student s) {
        return new StudentProfileDto(s.getId(), s.getName(), s.getEmail(), s.getPhone(), s.getCollege(),
                s.getHomeLat(), s.getHomeLng(), s.getMaxTravelKm(), s.getPreferredRoles(),
                s.getEmergencyContactName(), s.getEmergencyContactPhone(), s.getReliabilityScore(),
                s.getCompletedShifts(), s.getNoShows(), s.getLateCancellations(), s.getLateCheckIns(),
                round1(s.getRatingAvg()), s.getRatingCount(), s.getCreatedAt());
    }

    public static BusinessProfileDto businessProfile(Business b) {
        return new BusinessProfileDto(b.getId(), b.getName(), b.getEmail(), b.getPhone(), b.getBusinessName(),
                b.getBusinessType(), b.getAddress(), b.getLat(), b.getLng(), b.isVerified(), b.isActive(),
                round1(b.getRatingAvg()), b.getRatingCount(), b.getCreatedAt());
    }

    public static MeDto me(User u) {
        StudentProfileDto student = u instanceof Student s ? studentProfile(s) : null;
        BusinessProfileDto business = u instanceof Business b ? businessProfile(b) : null;
        return new MeDto(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole(), student, business);
    }

    public static AvailabilityDto availability(AvailabilityWindow w) {
        return new AvailabilityDto(w.getId(), w.getStartAt(), w.getEndAt());
    }

    public static PaymentDto payment(Payment p) {
        Application a = p.getApplication();
        Shift s = a.getShift();
        return new PaymentDto(p.getId(), a.getId(), p.getAmount(), p.getStatus(), p.getGatewayOrderId(),
                p.getGatewayPaymentId(), p.getCreatedAt(), p.getFundedAt(), p.getReleasedAt(), s.getId(),
                s.getTitle(), s.getStartAt(), a.getStudent().getName(), s.getBusiness().getBusinessName(),
                a.getStatus());
    }

    public static NotificationDto notification(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(), n.isSeen(),
                n.getCreatedAt());
    }

    public static RatingDto rating(Rating r) {
        return new RatingDto(r.getId(), r.getApplication().getId(), r.getFromUser().displayName(), r.getStars(),
                r.getComment(), r.getCreatedAt(), r.getApplication().getShift().getTitle());
    }

    public static AdminUserDto adminUser(User u) {
        Integer reliability = null;
        String businessName = null;
        Boolean verified = null;
        if (u instanceof Student st) {
            reliability = st.getReliabilityScore();
        } else if (u instanceof Business biz) {
            businessName = biz.getBusinessName();
            verified = biz.isVerified();
        }
        return new AdminUserDto(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole(), u.isActive(),
                u.getCreatedAt(), reliability, businessName, verified);
    }

    public static SosDto sos(SosAlert s) {
        Student st = s.getStudent();
        Application a = s.getApplication();
        String shiftTitle = a == null ? null : a.getShift().getTitle();
        Business b = a == null ? null : a.getShift().getBusiness();
        return new SosDto(s.getId(), a == null ? null : a.getId(), st.getName(), st.getPhone(),
                st.getEmergencyContactName(), st.getEmergencyContactPhone(), shiftTitle,
                b == null ? null : b.getBusinessName(), b == null ? null : b.getPhone(), s.getLat(), s.getLng(),
                s.getMessage(), s.getCreatedAt(), s.isResolved());
    }

    public static boolean isAdmin(User u) {
        return u instanceof Admin;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
