package com.shiftmate.service;

import com.shiftmate.domain.Application;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.SosAlert;
import com.shiftmate.domain.Student;
import com.shiftmate.dto.Requests.SosRequest;
import com.shiftmate.dto.Responses.MessageDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.SosAlertRepository;
import com.shiftmate.repository.StudentRepository;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SOS button: alerts the admins and the business with the student's live location. */
@Service
public class SafetyService {

    private final StudentRepository students;
    private final ApplicationRepository applications;
    private final SosAlertRepository alerts;
    private final NotificationService notifications;

    public SafetyService(StudentRepository students, ApplicationRepository applications, SosAlertRepository alerts,
                         NotificationService notifications) {
        this.students = students;
        this.applications = applications;
        this.alerts = alerts;
        this.notifications = notifications;
    }

    @Transactional
    public MessageDto raise(Long studentId, SosRequest req) {
        Student student = students.findById(studentId).orElseThrow(() -> ApiException.notFound("Student not found"));
        Application app = null;
        if (req.applicationId() != null) {
            app = applications.findById(req.applicationId())
                    .filter(a -> a.getStudent().getId().equals(studentId))
                    .orElse(null);
        }
        alerts.save(new SosAlert(student, app, req.lat(), req.lng(), req.message()));

        String where = req.lat() != null && req.lng() != null
                ? String.format(Locale.ROOT, "Location: https://maps.google.com/?q=%.6f,%.6f", req.lat(), req.lng())
                : "Location not shared.";
        String phone = student.getPhone() != null ? " Phone: " + student.getPhone() + "." : "";
        String context = app != null ? " during \"" + app.getShift().getTitle() + "\" at "
                + app.getShift().getBusiness().getBusinessName() : "";
        String text = student.getName() + " pressed SOS" + context + "." + phone + " " + where
                + (req.message() != null && !req.message().isBlank() ? " Message: " + req.message() : "");

        notifications.notifyAdmins(NotificationType.SOS, "SOS from " + student.getName(), text, "/admin", true);
        if (app != null) {
            notifications.notify(app.getShift().getBusiness(), NotificationType.SOS,
                    "SOS from " + student.getName(), text, "/business/shifts/" + app.getShift().getId(), true);
        }
        return new MessageDto("Help request sent to ShiftMate and the venue. If you are in danger, call 112 now.");
    }
}
