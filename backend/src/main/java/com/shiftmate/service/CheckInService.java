package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import com.shiftmate.core.Geo;
import com.shiftmate.core.QrTokenCodec;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.domain.Student;
import com.shiftmate.dto.Requests.CheckInRequest;
import com.shiftmate.dto.Responses.ApplicationDto;
import com.shiftmate.dto.Responses.QrDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.ShiftRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * QR check-in / check-out.
 *
 * The business shows a QR code that changes every 15 seconds on a phone or
 * tablet at the venue. The student scans it with ShiftMate; the app also sends
 * the phone's GPS location. The server checks:
 *   1. the QR signature and that it's from the last few seconds (no screenshots)
 *   2. the student is booked for that shift
 *   3. the phone is within the allowed radius of the venue
 *   4. the time is inside the check-in window
 * The first scan checks in, the second scan checks out.
 */
@Service
public class CheckInService {

    private final ShiftRepository shifts;
    private final ApplicationRepository applications;
    private final QrTokenCodec codec;
    private final QrImageService qrImages;
    private final PaymentService payments;
    private final NotificationService notifications;
    private final ApplicationService applicationService;
    private final AppProperties props;

    public CheckInService(ShiftRepository shifts, ApplicationRepository applications, QrTokenCodec codec,
                          QrImageService qrImages, PaymentService payments, NotificationService notifications,
                          ApplicationService applicationService, AppProperties props) {
        this.shifts = shifts;
        this.applications = applications;
        this.codec = codec;
        this.qrImages = qrImages;
        this.payments = payments;
        this.notifications = notifications;
        this.applicationService = applicationService;
        this.props = props;
    }

    /** The live QR for the business's screen. The frontend asks for a new one every few seconds. */
    @Transactional(readOnly = true)
    public QrDto currentQr(Long businessId, Long shiftId) {
        Shift shift = shifts.findById(shiftId).orElseThrow(() -> ApiException.notFound("Shift not found"));
        if (!shift.getBusiness().getId().equals(businessId)) {
            throw ApiException.forbidden("This shift belongs to another business");
        }
        if (shift.getStatus() == ShiftStatus.CANCELLED || shift.getStatus() == ShiftStatus.COMPLETED) {
            throw ApiException.badRequest("This shift is " + shift.getStatus().name().toLowerCase());
        }
        LocalDateTime now = LocalDateTime.now();
        int opensBefore = props.qr().checkinOpensMinutesBefore();
        if (now.isBefore(shift.getStartAt().minusMinutes(opensBefore))) {
            throw ApiException.badRequest("The check-in QR opens " + opensBefore + " minutes before the shift starts ("
                    + Fmt.when(shift.getStartAt().minusMinutes(opensBefore)) + ")");
        }
        Instant instant = Instant.now();
        long window = codec.window(instant);
        String token = codec.token(shift.getId(), window);
        return new QrDto(shift.getId(), token, codec.code(shift.getId(), window),
                qrImages.pngBase64(token, 360), codec.secondsLeft(instant), codec.periodSeconds());
    }

    @Transactional
    public ApplicationDto scan(Long studentId, CheckInRequest req) {
        Instant instant = Instant.now();
        int grace = props.qr().graceWindows();
        Application app;
        if (req.token() != null && !req.token().isBlank()) {
            Long shiftId = codec.verifyToken(req.token(), instant, grace).orElseThrow(() -> ApiException.badRequest(
                    "This QR code is invalid or expired. Scan the live code on the venue's screen."));
            app = applications.findByShiftIdAndStudentId(shiftId, studentId)
                    .orElseThrow(() -> ApiException.badRequest("You are not booked for this shift"));
        } else if (req.code() != null && req.applicationId() != null) {
            app = applications.findById(req.applicationId())
                    .filter(a -> a.getStudent().getId().equals(studentId))
                    .orElseThrow(() -> ApiException.notFound("Booking not found"));
            if (!codec.verifyCode(app.getShift().getId(), req.code(), instant, grace)) {
                throw ApiException.badRequest("Wrong or expired code. Enter the code currently shown at the venue.");
            }
        } else {
            throw ApiException.badRequest("Scan the QR code or enter the 6-digit code");
        }

        Shift shift = app.getShift();
        double distance = Geo.distanceMeters(req.lat(), req.lng(), shift.getLat(), shift.getLng());
        int radius = props.qr().checkinRadiusMeters();
        if (props.qr().enforceLocation() && distance > radius) {
            throw ApiException.badRequest(String.format(
                    "You seem to be %.0f m from the venue. Check-in only works within %d m of it.", distance, radius));
        }

        LocalDateTime now = LocalDateTime.now();
        Student student = app.getStudent();
        if (app.getStatus() == ApplicationStatus.ACCEPTED) {
            int opensBefore = props.qr().checkinOpensMinutesBefore();
            if (now.isBefore(shift.getStartAt().minusMinutes(opensBefore))) {
                throw ApiException.badRequest("Check-in opens " + opensBefore + " minutes before the shift starts");
            }
            if (now.isAfter(shift.getEndAt())) {
                throw ApiException.badRequest("This shift has already ended");
            }
            app.moveTo(ApplicationStatus.CHECKED_IN);
            app.setCheckInAt(now);
            app.setCheckInDistanceM((double) Math.round(distance));
            boolean late = now.isAfter(shift.getStartAt().plusMinutes(props.qr().lateAfterMinutes()));
            app.setLateCheckIn(late);
            if (late) {
                student.setLateCheckIns(student.getLateCheckIns() + 1);
                student.recomputeReliability();
            }
            notifications.notify(shift.getBusiness(), NotificationType.CHECKED_IN,
                    student.getName() + " checked in" + (late ? " (late)" : ""),
                    student.getName() + " checked in for \"" + shift.getTitle() + "\" at " + Fmt.time(now) + ".",
                    "/business/shifts/" + shift.getId(), false);
        } else if (app.getStatus() == ApplicationStatus.CHECKED_IN) {
            app.moveTo(ApplicationStatus.COMPLETED);
            app.setCheckOutAt(now);
            student.setCompletedShifts(student.getCompletedShifts() + 1);
            student.recomputeReliability();
            payments.releaseFor(app);
            notifications.notify(shift.getBusiness(), NotificationType.CHECKED_OUT,
                    student.getName() + " checked out",
                    student.getName() + " finished \"" + shift.getTitle() + "\". Please rate them.",
                    "/business/shifts/" + shift.getId(), false);
            notifications.notify(student, NotificationType.CHECKED_OUT, "Shift complete - great work!",
                    "You checked out of \"" + shift.getTitle() + "\". Rate " + shift.getBusiness().getBusinessName()
                            + " to help other students.", "/student/my-shifts", false);
        } else {
            throw ApiException.badRequest("You can't check in for this shift right now (status: "
                    + app.getStatus().name().toLowerCase().replace('_', ' ') + ")");
        }
        return applicationService.toStudentDto(app);
    }
}
