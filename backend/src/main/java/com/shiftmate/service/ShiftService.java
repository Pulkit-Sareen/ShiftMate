package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import com.shiftmate.core.MatchingStrategy.MatchResult;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.BusinessType;
import com.shiftmate.domain.JobRole;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.domain.Student;
import com.shiftmate.dto.Requests.CreateShiftRequest;
import com.shiftmate.dto.Responses.ApplicationDto;
import com.shiftmate.dto.Responses.BusinessShiftDetailDto;
import com.shiftmate.dto.Responses.ShiftDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.BusinessRepository;
import com.shiftmate.repository.ShiftRepository;
import com.shiftmate.repository.StudentRepository;
import com.shiftmate.service.MatchingService.Candidate;
import com.shiftmate.service.MatchingService.StudentContext;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Posting, listing, browsing and cancelling shifts. */
@Service
public class ShiftService {

    private static final Set<ApplicationStatus> CANCELLABLE =
            EnumSet.of(ApplicationStatus.APPLIED, ApplicationStatus.OFFERED, ApplicationStatus.ACCEPTED);

    private final ShiftRepository shifts;
    private final BusinessRepository businesses;
    private final StudentRepository students;
    private final ApplicationRepository applications;
    private final MatchingService matching;
    private final ApplicationService applicationService;
    private final PaymentService paymentService;
    private final NotificationService notifications;
    private final AppProperties props;

    public ShiftService(ShiftRepository shifts, BusinessRepository businesses, StudentRepository students,
                        ApplicationRepository applications, MatchingService matching,
                        ApplicationService applicationService, PaymentService paymentService,
                        NotificationService notifications, AppProperties props) {
        this.shifts = shifts;
        this.businesses = businesses;
        this.students = students;
        this.applications = applications;
        this.matching = matching;
        this.applicationService = applicationService;
        this.paymentService = paymentService;
        this.notifications = notifications;
        this.props = props;
    }

    // ------------------------------------------------------------------ business side

    @Transactional
    public ShiftDto create(Long businessId, CreateShiftRequest req) {
        Business business = businesses.findById(businessId)
                .orElseThrow(() -> ApiException.notFound("Business not found"));
        if (!business.isVerified()) {
            throw ApiException.forbidden("Your business is waiting for admin verification. You can post shifts once it's approved.");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!req.endAt().isAfter(req.startAt())) {
            throw ApiException.badRequest("End time must be after the start time");
        }
        if (req.startAt().isBefore(now.plusMinutes(5))) {
            throw ApiException.badRequest("Start time must be in the future");
        }
        if (req.startAt().isAfter(now.plusDays(90))) {
            throw ApiException.badRequest("Shifts can be posted up to 90 days in advance");
        }
        if (Duration.between(req.startAt(), req.endAt()).toMinutes() > 16 * 60) {
            throw ApiException.badRequest("A shift can be at most 16 hours long");
        }
        if (business.getBusinessType() == BusinessType.BAR && !req.confirmNoAlcoholService()) {
            throw ApiException.badRequest("Bars must confirm that students will not serve alcohol");
        }
        Double lat = req.lat() != null ? req.lat() : business.getLat();
        Double lng = req.lng() != null ? req.lng() : business.getLng();
        if (lat == null || lng == null) {
            throw ApiException.badRequest("Please set the venue location on the map");
        }

        Shift shift = new Shift(business);
        shift.setTitle(req.title().trim());
        shift.setJobRole(req.jobRole());
        shift.setDescription(req.description());
        shift.setStartAt(req.startAt());
        shift.setEndAt(req.endAt());
        shift.setPay(req.pay());
        shift.setSlots(req.slots());
        shift.setMinReliability(req.minReliability());
        shift.setInstantBook(req.instantBook());
        shift.setAutoReplace(req.autoReplace());
        shift.setAddress(req.address() == null || req.address().isBlank() ? business.getAddress() : req.address());
        shift.setLat(lat);
        shift.setLng(lng);
        shift = shifts.save(shift);

        for (Candidate c : matching.studentsToNotify(shift, props.matching().notifyMinScore(), 15)) {
            notifications.notify(c.student(), NotificationType.NEW_MATCH, "New shift for you: " + shift.getTitle(),
                    business.getBusinessName() + " - " + Fmt.when(shift.getStartAt()) + " - " + Fmt.inr(shift.getPay())
                            + " - " + c.match().score() + "% match",
                    "/student/shifts/" + shift.getId(), false);
        }
        return Mapper.shift(shift);
    }

    @Transactional(readOnly = true)
    public List<ShiftDto> forBusiness(Long businessId) {
        return shifts.findByBusinessIdOrderByStartAtDesc(businessId).stream().map(Mapper::shift).toList();
    }

    @Transactional(readOnly = true)
    public BusinessShiftDetailDto detailForBusiness(Long businessId, Long shiftId) {
        Shift shift = loadOwned(businessId, shiftId);
        List<ApplicationDto> list = new ArrayList<>();
        for (Application a : applications.findByShiftIdOrderByMatchScoreDesc(shiftId)) {
            MatchResult fresh = null;
            if (a.getStatus() == ApplicationStatus.APPLIED && shift.getStatus() == ShiftStatus.OPEN) {
                fresh = matching.evaluate(a.getStudent(), shift, true);
            }
            list.add(applicationService.toBusinessDto(a, fresh));
        }
        // Booked people first, then pending applicants by match score
        list.sort(Comparator.comparingInt((ApplicationDto d) -> statusOrder(d.status()))
                .thenComparing(d -> -(d.match() != null ? d.match().score() : d.matchScore())));
        return new BusinessShiftDetailDto(Mapper.shift(shift), list);
    }

    @Transactional
    public ShiftDto cancel(Long businessId, Long shiftId) {
        Shift shift = loadOwned(businessId, shiftId);
        if (shift.getStatus() != ShiftStatus.OPEN) {
            throw ApiException.badRequest("Only shifts that haven't started can be cancelled");
        }
        shift.moveTo(ShiftStatus.CANCELLED);
        LocalDateTime now = LocalDateTime.now();
        for (Application a : applications.findByShiftIdOrderByMatchScoreDesc(shiftId)) {
            if (!CANCELLABLE.contains(a.getStatus())) {
                continue;
            }
            boolean wasBooked = a.getStatus() == ApplicationStatus.ACCEPTED;
            a.moveTo(ApplicationStatus.CANCELLED);
            a.setCancelledAt(now);
            paymentService.refundFor(a);
            notifications.notify(a.getStudent(), NotificationType.SHIFT_CANCELLED, "Shift cancelled: " + shift.getTitle(),
                    shift.getBusiness().getBusinessName() + " cancelled the shift on " + Fmt.when(shift.getStartAt())
                            + ". Sorry about that! This doesn't affect your reliability score.",
                    "/student/my-shifts", wasBooked);
        }
        return Mapper.shift(shift);
    }

    // ------------------------------------------------------------------ student side

    @Transactional(readOnly = true)
    public List<ShiftDto> browse(Long studentId, JobRole role, BigDecimal minPay, LocalDate date, Double maxKm) {
        Student student = students.findById(studentId).orElseThrow(() -> ApiException.notFound("Student not found"));
        StudentContext ctx = matching.context(student);
        Map<Long, Application> mine = new HashMap<>();
        for (Application a : applications.findForStudent(studentId)) {
            mine.put(a.getShift().getId(), a);
        }
        List<ShiftDto> result = new ArrayList<>();
        for (Shift s : shifts.findUpcoming(ShiftStatus.OPEN, LocalDateTime.now())) {
            if (role != null && s.getJobRole() != role) {
                continue;
            }
            if (minPay != null && s.getPay().compareTo(minPay) < 0) {
                continue;
            }
            if (date != null && !s.getStartAt().toLocalDate().equals(date)) {
                continue;
            }
            MatchResult m = matching.evaluate(ctx, s, false);
            if (maxKm != null && m.distanceKm() != null && m.distanceKm() > maxKm) {
                continue;
            }
            result.add(Mapper.shift(s, m, mine.get(s.getId())));
        }
        result.sort(Comparator.comparing((ShiftDto d) -> !d.match().eligible())
                .thenComparing(d -> -d.match().score())
                .thenComparing(ShiftDto::startAt));
        return result;
    }

    @Transactional(readOnly = true)
    public List<ShiftDto> recommended(Long studentId) {
        return browse(studentId, null, null, null, null).stream()
                .filter(d -> d.match().eligible() && d.filledCount() < d.slots() && d.myApplicationId() == null)
                .limit(10)
                .toList();
    }

    @Transactional(readOnly = true)
    public ShiftDto detailForStudent(Long studentId, Long shiftId) {
        Student student = students.findById(studentId).orElseThrow(() -> ApiException.notFound("Student not found"));
        Shift shift = shifts.findById(shiftId).orElseThrow(() -> ApiException.notFound("Shift not found"));
        Application mine = applications.findByShiftIdAndStudentId(shiftId, studentId).orElse(null);
        MatchResult m = null;
        if (shift.getStatus() == ShiftStatus.OPEN && shift.getStartAt().isAfter(LocalDateTime.now())) {
            boolean applied = mine != null && mine.getStatus() != ApplicationStatus.WITHDRAWN;
            m = matching.evaluate(student, shift, applied);
        }
        return Mapper.shift(shift, m, mine);
    }

    private Shift loadOwned(Long businessId, Long shiftId) {
        Shift shift = shifts.findById(shiftId).orElseThrow(() -> ApiException.notFound("Shift not found"));
        if (!shift.getBusiness().getId().equals(businessId)) {
            throw ApiException.forbidden("This shift belongs to another business");
        }
        return shift;
    }

    private static int statusOrder(ApplicationStatus s) {
        return switch (s) {
            case CHECKED_IN -> 0;
            case ACCEPTED -> 1;
            case COMPLETED -> 2;
            case OFFERED -> 3;
            case APPLIED -> 4;
            default -> 5;
        };
    }
}
