package com.shiftmate.web;

import com.shiftmate.config.AuthUser;
import com.shiftmate.dto.Requests.LoginRequest;
import com.shiftmate.dto.Requests.RegisterBusinessRequest;
import com.shiftmate.dto.Requests.RegisterStudentRequest;
import com.shiftmate.dto.Responses.AuthResponse;
import com.shiftmate.dto.Responses.MeDto;
import com.shiftmate.service.AuthService;
import com.shiftmate.service.ProfileService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService auth;
    private final ProfileService profiles;

    public AuthController(AuthService auth, ProfileService profiles) {
        this.auth = auth;
        this.profiles = profiles;
    }

    @PostMapping("/api/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @PostMapping("/api/auth/register/student")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registerStudent(@Valid @RequestBody RegisterStudentRequest req) {
        return auth.registerStudent(req);
    }

    @PostMapping("/api/auth/register/business")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registerBusiness(@Valid @RequestBody RegisterBusinessRequest req) {
        return auth.registerBusiness(req);
    }

    @GetMapping("/api/me")
    public MeDto me(@AuthenticationPrincipal AuthUser me) {
        return profiles.me(me.id());
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
