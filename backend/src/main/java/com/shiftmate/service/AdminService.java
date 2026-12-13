package com.shiftmate.service;

import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.JobRole;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.PaymentStatus;
import com.shiftmate.domain.Role;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.domain.SosAlert;
import com.shiftmate.domain.User;
import com.shiftmate.dto.Responses.AdminStatsDto;
import com.shiftmate.dto.Responses.AdminUserDto;
import com.shiftmate.dto.Responses.BusinessProfileDto;
import com.shiftmate.dto.Responses.LabelCount;
import com.shiftmate.dto.Responses.SosDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.BusinessRepository;
import com.shiftmate.repository.PaymentRepository;
import com.shiftmate.repository.ShiftRepository;
import com.shiftmate.repository.SosAlertRepository;
import com.shiftmate.repository.UserRepository;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private final UserRepository users;
    private final BusinessRepository businesses;
    private final ShiftRepository shifts;
    private final ApplicationRepository applications;
    private final PaymentRepository payments;
    private final SosAlertRepository alerts;
    private final NotificationService notifications;

    public AdminService(UserRepository users, BusinessRepository businesses, ShiftRepository shifts,
                        ApplicationRepository applications, PaymentRepository payments, SosAlertRepository alerts,
                        NotificationService notifications) {
        this.users = users;
        this.businesses = businesses;
        this.shifts = shifts;
        this.applications = applications;
        this.payments = payments;
        this.alerts = alerts;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public AdminStatsDto stats() {
        long students = users.countByRole(Role.STUDENT);
        long businessCount = users.countByRole(Role.BUSINESS);
        long pending = businesses.countByVerifiedFalse();
        long open = shifts.countByStatus(ShiftStatus.OPEN);
        long completed = shifts.countByStatus(ShiftStatus.COMPLETED);
        long total = shifts.count();

        double fillRate = 0;
        List<Object[]> fs = shifts.filledAndSlots(ShiftStatus.CANCELLED);
        if (!fs.isEmpty() && fs.get(0) != null) {
            long filled = ((Number) fs.get(0)[0]).longValue();
            long slots = ((Number) fs.get(0)[1]).longValue();
            fillRate = slots == 0 ? 0 : round2((double) filled / slots);
        }

        long done = applications.countByStatus(ApplicationStatus.COMPLETED);
        long noShows = applications.countByStatus(ApplicationStatus.NO_SHOW);
        double noShowRate = done + noShows == 0 ? 0 : round2((double) noShows / (done + noShows));

        Map<JobRole, Long> byRole = new EnumMap<>(JobRole.class);
        for (JobRole r : JobRole.values()) {
            byRole.put(r, 0L);
        }
        for (Object[] row : shifts.countByJobRole()) {
            byRole.put((JobRole) row[0], ((Number) row[1]).longValue());
        }
        List<LabelCount> roleCounts = new ArrayList<>();
        byRole.forEach((role, count) -> roleCounts.add(new LabelCount(role.name(), count)));

        // Shifts per day, from 6 days ago to 7 days ahead
        LocalDate today = LocalDate.now();
        Map<LocalDate, Long> perDay = new LinkedHashMap<>();
        for (int i = -6; i <= 7; i++) {
            perDay.put(today.plusDays(i), 0L);
        }
        for (Shift s : shifts.findByStartAtBetween(today.minusDays(6).atStartOfDay(), today.plusDays(8).atStartOfDay())) {
            perDay.computeIfPresent(s.getStartAt().toLocalDate(), (d, c) -> c + 1);
        }
        List<LabelCount> dayCounts = new ArrayList<>();
        perDay.forEach((d, c) -> dayCounts.add(new LabelCount(DAY.format(d), c)));

        return new AdminStatsDto(students, businessCount, pending, open, completed, total, fillRate, noShowRate,
                payments.sumByStatus(PaymentStatus.RELEASED), alerts.countByResolvedFalse(), roleCounts, dayCounts);
    }

    @Transactional(readOnly = true)
    public List<BusinessProfileDto> businesses() {
        return businesses.findAllByOrderByVerifiedAscCreatedAtDesc().stream().map(Mapper::businessProfile).toList();
    }

    @Transactional
    public BusinessProfileDto setVerified(Long businessId, boolean verified) {
        Business b = businesses.findById(businessId).orElseThrow(() -> ApiException.notFound("Business not found"));
        b.setVerified(verified);
        notifications.notify(b, NotificationType.ACCOUNT,
                verified ? "Your business is verified" : "Verification removed",
                verified ? "You can now post shifts on ShiftMate." : "Please contact support to restore verification.",
                "/business", true);
        return Mapper.businessProfile(b);
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> users() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(Mapper::adminUser).toList();
    }

    @Transactional
    public AdminUserDto setActive(Long adminId, Long userId, boolean active) {
        if (adminId.equals(userId)) {
            throw ApiException.badRequest("You can't deactivate your own account");
        }
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (u.getRole() == Role.ADMIN) {
            throw ApiException.badRequest("Admin accounts can't be deactivated here");
        }
        u.setActive(active);
        return Mapper.adminUser(u);
    }

    @Transactional(readOnly = true)
    public List<SosDto> sosAlerts() {
        return alerts.findTop50ByOrderByCreatedAtDesc().stream().map(Mapper::sos).toList();
    }

    @Transactional
    public SosDto resolveSos(Long id) {
        SosAlert alert = alerts.findById(id).orElseThrow(() -> ApiException.notFound("Alert not found"));
        alert.resolve();
        return Mapper.sos(alert);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
