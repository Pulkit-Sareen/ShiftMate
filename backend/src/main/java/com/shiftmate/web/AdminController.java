package com.shiftmate.web;

import com.shiftmate.config.AuthUser;
import com.shiftmate.dto.Requests.SetActiveRequest;
import com.shiftmate.dto.Requests.VerifyBusinessRequest;
import com.shiftmate.dto.Responses.AdminStatsDto;
import com.shiftmate.dto.Responses.AdminUserDto;
import com.shiftmate.dto.Responses.BusinessProfileDto;
import com.shiftmate.dto.Responses.SosDto;
import com.shiftmate.service.AdminService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/stats")
    public AdminStatsDto stats() {
        return admin.stats();
    }

    @GetMapping("/businesses")
    public List<BusinessProfileDto> businesses() {
        return admin.businesses();
    }

    @PostMapping("/businesses/{id}/verify")
    public BusinessProfileDto verify(@PathVariable("id") Long id, @RequestBody VerifyBusinessRequest req) {
        return admin.setVerified(id, req.verified());
    }

    @GetMapping("/users")
    public List<AdminUserDto> users() {
        return admin.users();
    }

    @PostMapping("/users/{id}/active")
    public AdminUserDto setActive(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id,
                                  @RequestBody SetActiveRequest req) {
        return admin.setActive(me.id(), id, req.active());
    }

    @GetMapping("/sos")
    public List<SosDto> sos() {
        return admin.sosAlerts();
    }

    @PostMapping("/sos/{id}/resolve")
    public SosDto resolve(@PathVariable("id") Long id) {
        return admin.resolveSos(id);
    }
}
