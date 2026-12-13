package com.shiftmate.web;

import com.shiftmate.config.AuthUser;
import com.shiftmate.domain.JobRole;
import com.shiftmate.dto.Requests.AvailabilityRequest;
import com.shiftmate.dto.Requests.CheckInRequest;
import com.shiftmate.dto.Requests.OfferResponseRequest;
import com.shiftmate.dto.Requests.SosRequest;
import com.shiftmate.dto.Requests.UpdateStudentProfileRequest;
import com.shiftmate.dto.Responses.ApplicationDto;
import com.shiftmate.dto.Responses.AvailabilityDto;
import com.shiftmate.dto.Responses.EarningsDto;
import com.shiftmate.dto.Responses.MessageDto;
import com.shiftmate.dto.Responses.ShiftDto;
import com.shiftmate.dto.Responses.StudentProfileDto;
import com.shiftmate.service.ApplicationService;
import com.shiftmate.service.CheckInService;
import com.shiftmate.service.PaymentService;
import com.shiftmate.service.ProfileService;
import com.shiftmate.service.SafetyService;
import com.shiftmate.service.ShiftService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for students. Only users with the STUDENT role can reach /api/student/**. */
@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final ProfileService profiles;
    private final ShiftService shifts;
    private final ApplicationService applications;
    private final CheckInService checkIns;
    private final PaymentService payments;
    private final SafetyService safety;

    public StudentController(ProfileService profiles, ShiftService shifts, ApplicationService applications,
                             CheckInService checkIns, PaymentService payments, SafetyService safety) {
        this.profiles = profiles;
        this.shifts = shifts;
        this.applications = applications;
        this.checkIns = checkIns;
        this.payments = payments;
        this.safety = safety;
    }

    @GetMapping("/profile")
    public StudentProfileDto profile(@AuthenticationPrincipal AuthUser me) {
        return profiles.studentProfile(me.id());
    }

    @PutMapping("/profile")
    public StudentProfileDto updateProfile(@AuthenticationPrincipal AuthUser me,
                                           @Valid @RequestBody UpdateStudentProfileRequest req) {
        return profiles.updateStudent(me.id(), req);
    }

    @GetMapping("/availability")
    public List<AvailabilityDto> availability(@AuthenticationPrincipal AuthUser me) {
        return profiles.availability(me.id());
    }

    @PostMapping("/availability")
    @ResponseStatus(HttpStatus.CREATED)
    public AvailabilityDto addAvailability(@AuthenticationPrincipal AuthUser me,
                                           @Valid @RequestBody AvailabilityRequest req) {
        return profiles.addAvailability(me.id(), req);
    }

    @DeleteMapping("/availability/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAvailability(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        profiles.deleteAvailability(me.id(), id);
    }

    @GetMapping("/recommended")
    public List<ShiftDto> recommended(@AuthenticationPrincipal AuthUser me) {
        return shifts.recommended(me.id());
    }

    @GetMapping("/shifts")
    public List<ShiftDto> browse(@AuthenticationPrincipal AuthUser me,
                                 @RequestParam(name = "role", required = false) JobRole role,
                                 @RequestParam(name = "minPay", required = false) BigDecimal minPay,
                                 @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @RequestParam(name = "maxKm", required = false) Double maxKm) {
        return shifts.browse(me.id(), role, minPay, date, maxKm);
    }

    @GetMapping("/shifts/{id}")
    public ShiftDto shift(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return shifts.detailForStudent(me.id(), id);
    }

    @PostMapping("/shifts/{id}/apply")
    public ApplicationDto apply(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return applications.apply(me.id(), id);
    }

    @GetMapping("/applications")
    public List<ApplicationDto> myApplications(@AuthenticationPrincipal AuthUser me) {
        return applications.forStudent(me.id());
    }

    @PostMapping("/applications/{id}/withdraw")
    public ApplicationDto withdraw(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return applications.withdraw(me.id(), id);
    }

    @PostMapping("/applications/{id}/cancel")
    public ApplicationDto cancel(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return applications.cancelBooking(me.id(), id);
    }

    @PostMapping("/applications/{id}/offer")
    public ApplicationDto respondToOffer(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id,
                                         @RequestBody OfferResponseRequest req) {
        return applications.respondToOffer(me.id(), id, req.accept());
    }

    @PostMapping("/checkin")
    public ApplicationDto checkIn(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CheckInRequest req) {
        return checkIns.scan(me.id(), req);
    }

    @GetMapping("/earnings")
    public EarningsDto earnings(@AuthenticationPrincipal AuthUser me) {
        return payments.earnings(me.id());
    }

    @PostMapping("/sos")
    public MessageDto sos(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody SosRequest req) {
        return safety.raise(me.id(), req);
    }
}
