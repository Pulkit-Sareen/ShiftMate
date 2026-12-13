package com.shiftmate.web;

import com.shiftmate.config.AuthUser;
import com.shiftmate.dto.Requests.CreateShiftRequest;
import com.shiftmate.dto.Requests.PaymentVerifyRequest;
import com.shiftmate.dto.Requests.UpdateBusinessProfileRequest;
import com.shiftmate.dto.Responses.ApplicationDto;
import com.shiftmate.dto.Responses.AutoFillDto;
import com.shiftmate.dto.Responses.BusinessProfileDto;
import com.shiftmate.dto.Responses.BusinessShiftDetailDto;
import com.shiftmate.dto.Responses.PaymentDto;
import com.shiftmate.dto.Responses.PaymentOrderDto;
import com.shiftmate.dto.Responses.QrDto;
import com.shiftmate.dto.Responses.ShiftDto;
import com.shiftmate.service.ApplicationService;
import com.shiftmate.service.CheckInService;
import com.shiftmate.service.PaymentService;
import com.shiftmate.service.ProfileService;
import com.shiftmate.service.ShiftService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for hotels, restaurants, bars and event organisers. */
@RestController
@RequestMapping("/api/business")
public class BusinessController {

    private final ProfileService profiles;
    private final ShiftService shifts;
    private final ApplicationService applications;
    private final CheckInService checkIns;
    private final PaymentService payments;

    public BusinessController(ProfileService profiles, ShiftService shifts, ApplicationService applications,
                              CheckInService checkIns, PaymentService payments) {
        this.profiles = profiles;
        this.shifts = shifts;
        this.applications = applications;
        this.checkIns = checkIns;
        this.payments = payments;
    }

    @GetMapping("/profile")
    public BusinessProfileDto profile(@AuthenticationPrincipal AuthUser me) {
        return profiles.businessProfile(me.id());
    }

    @PutMapping("/profile")
    public BusinessProfileDto updateProfile(@AuthenticationPrincipal AuthUser me,
                                            @Valid @RequestBody UpdateBusinessProfileRequest req) {
        return profiles.updateBusiness(me.id(), req);
    }

    @GetMapping("/shifts")
    public List<ShiftDto> myShifts(@AuthenticationPrincipal AuthUser me) {
        return shifts.forBusiness(me.id());
    }

    @PostMapping("/shifts")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftDto create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CreateShiftRequest req) {
        return shifts.create(me.id(), req);
    }

    @GetMapping("/shifts/{id}")
    public BusinessShiftDetailDto detail(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return shifts.detailForBusiness(me.id(), id);
    }

    @PostMapping("/shifts/{id}/cancel")
    public ShiftDto cancel(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return shifts.cancel(me.id(), id);
    }

    @PostMapping("/shifts/{id}/autofill")
    public AutoFillDto autoFill(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        int booked = applications.autoFill(me.id(), id);
        return new AutoFillDto(booked, shifts.detailForBusiness(me.id(), id));
    }

    @GetMapping("/shifts/{id}/qr")
    public QrDto qr(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return checkIns.currentQr(me.id(), id);
    }

    @PostMapping("/applications/{id}/accept")
    public ApplicationDto accept(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return applications.accept(me.id(), id);
    }

    @PostMapping("/applications/{id}/reject")
    public ApplicationDto reject(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return applications.reject(me.id(), id);
    }

    @GetMapping("/payments")
    public List<PaymentDto> payments(@AuthenticationPrincipal AuthUser me) {
        return payments.forBusiness(me.id());
    }

    @PostMapping("/payments/{id}/order")
    public PaymentOrderDto createOrder(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        return payments.createOrder(me.id(), id);
    }

    @PostMapping("/payments/{id}/verify")
    public PaymentDto verify(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id,
                             @RequestBody(required = false) PaymentVerifyRequest req) {
        return payments.verify(me.id(), id, req);
    }
}
