package com.shiftmate.service;

import com.shiftmate.config.JwtService;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Student;
import com.shiftmate.domain.User;
import com.shiftmate.dto.Requests.LoginRequest;
import com.shiftmate.dto.Requests.RegisterBusinessRequest;
import com.shiftmate.dto.Requests.RegisterStudentRequest;
import com.shiftmate.dto.Responses.AuthResponse;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.UserRepository;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final NotificationService notifications;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       NotificationService notifications) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.notifications = notifications;
    }

    @Transactional
    public AuthResponse registerStudent(RegisterStudentRequest req) {
        String email = normalise(req.email());
        ensureEmailFree(email);
        Student s = new Student();
        s.setName(req.name().trim());
        s.setEmail(email);
        s.setPasswordHash(encoder.encode(req.password()));
        s.setPhone(blankToNull(req.phone()));
        s.setCollege(blankToNull(req.college()));
        s.setEmergencyContactName(blankToNull(req.emergencyContactName()));
        s.setEmergencyContactPhone(blankToNull(req.emergencyContactPhone()));
        s.recomputeReliability();
        users.save(s);
        notifications.notify(s, NotificationType.WELCOME, "Welcome to ShiftMate!",
                "Add your home location and when you're free, so we can match you with the best shifts.",
                "/student/profile", false);
        return new AuthResponse(jwt.generate(s), Mapper.me(s));
    }

    @Transactional
    public AuthResponse registerBusiness(RegisterBusinessRequest req) {
        String email = normalise(req.email());
        ensureEmailFree(email);
        Business b = new Business();
        b.setName(req.name().trim());
        b.setEmail(email);
        b.setPasswordHash(encoder.encode(req.password()));
        b.setPhone(blankToNull(req.phone()));
        b.setBusinessName(req.businessName().trim());
        b.setBusinessType(req.businessType());
        b.setAddress(req.address().trim());
        b.setLat(req.lat());
        b.setLng(req.lng());
        b.setVerified(false);
        users.save(b);
        notifications.notify(b, NotificationType.WELCOME, "Welcome to ShiftMate!",
                "Our team will verify your business shortly. You can post shifts once it's approved.",
                "/business", false);
        notifications.notifyAdmins(NotificationType.ACCOUNT, "New business to verify",
                b.getBusinessName() + " (" + b.getBusinessType().name().toLowerCase().replace('_', ' ')
                        + ") just signed up.", "/admin", false);
        return new AuthResponse(jwt.generate(b), Mapper.me(b));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(normalise(req.email()))
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Wrong email or password"));
        if (!user.isActive()) {
            throw ApiException.forbidden("This account has been deactivated. Contact support.");
        }
        return new AuthResponse(jwt.generate(user), Mapper.me(user));
    }

    private void ensureEmailFree(String email) {
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
