package com.shiftmate.service;

import com.shiftmate.domain.AvailabilityWindow;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.PushSubscription;
import com.shiftmate.domain.Student;
import com.shiftmate.domain.User;
import com.shiftmate.dto.Requests.AvailabilityRequest;
import com.shiftmate.dto.Requests.PushSubscribeRequest;
import com.shiftmate.dto.Requests.UpdateBusinessProfileRequest;
import com.shiftmate.dto.Requests.UpdateStudentProfileRequest;
import com.shiftmate.dto.Responses.AvailabilityDto;
import com.shiftmate.dto.Responses.BusinessProfileDto;
import com.shiftmate.dto.Responses.MeDto;
import com.shiftmate.dto.Responses.StudentProfileDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.AvailabilityRepository;
import com.shiftmate.repository.BusinessRepository;
import com.shiftmate.repository.PushSubscriptionRepository;
import com.shiftmate.repository.StudentRepository;
import com.shiftmate.repository.UserRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profiles, availability and push-notification subscriptions. */
@Service
public class ProfileService {

    private final UserRepository users;
    private final StudentRepository students;
    private final BusinessRepository businesses;
    private final AvailabilityRepository availability;
    private final PushSubscriptionRepository pushSubscriptions;
    private final NotificationService notifications;

    public ProfileService(UserRepository users, StudentRepository students, BusinessRepository businesses,
                          AvailabilityRepository availability, PushSubscriptionRepository pushSubscriptions,
                          NotificationService notifications) {
        this.users = users;
        this.students = students;
        this.businesses = businesses;
        this.availability = availability;
        this.pushSubscriptions = pushSubscriptions;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public MeDto me(Long userId) {
        return Mapper.me(loadUser(userId));
    }

    // ---------- student

    @Transactional(readOnly = true)
    public StudentProfileDto studentProfile(Long studentId) {
        return Mapper.studentProfile(loadStudent(studentId));
    }

    @Transactional
    public StudentProfileDto updateStudent(Long studentId, UpdateStudentProfileRequest req) {
        Student s = loadStudent(studentId);
        if ((req.homeLat() == null) != (req.homeLng() == null)) {
            throw ApiException.badRequest("Home location needs both latitude and longitude");
        }
        s.setName(req.name().trim());
        s.setPhone(blankToNull(req.phone()));
        s.setCollege(blankToNull(req.college()));
        s.setHomeLat(req.homeLat());
        s.setHomeLng(req.homeLng());
        if (req.maxTravelKm() != null) {
            s.setMaxTravelKm(req.maxTravelKm());
        }
        s.setPreferredRoles(req.preferredRoles());
        s.setEmergencyContactName(blankToNull(req.emergencyContactName()));
        s.setEmergencyContactPhone(blankToNull(req.emergencyContactPhone()));
        return Mapper.studentProfile(s);
    }

    @Transactional(readOnly = true)
    public List<AvailabilityDto> availability(Long studentId) {
        return availability.findByStudentIdAndEndAtAfterOrderByStartAtAsc(studentId, LocalDateTime.now()).stream()
                .map(Mapper::availability).toList();
    }

    @Transactional
    public AvailabilityDto addAvailability(Long studentId, AvailabilityRequest req) {
        if (!req.endAt().isAfter(req.startAt())) {
            throw ApiException.badRequest("End time must be after the start time");
        }
        if (!req.endAt().isAfter(LocalDateTime.now())) {
            throw ApiException.badRequest("This time is already in the past");
        }
        if (Duration.between(req.startAt(), req.endAt()).toHours() > 72) {
            throw ApiException.badRequest("Add availability in blocks of up to 3 days");
        }
        Student s = loadStudent(studentId);
        return Mapper.availability(availability.save(new AvailabilityWindow(s, req.startAt(), req.endAt())));
    }

    @Transactional
    public void deleteAvailability(Long studentId, Long windowId) {
        AvailabilityWindow w = availability.findById(windowId)
                .orElseThrow(() -> ApiException.notFound("Availability not found"));
        if (!w.getStudent().getId().equals(studentId)) {
            throw ApiException.forbidden("Not your availability");
        }
        availability.delete(w);
    }

    // ---------- business

    @Transactional(readOnly = true)
    public BusinessProfileDto businessProfile(Long businessId) {
        return Mapper.businessProfile(loadBusiness(businessId));
    }

    @Transactional
    public BusinessProfileDto updateBusiness(Long businessId, UpdateBusinessProfileRequest req) {
        Business b = loadBusiness(businessId);
        b.setName(req.name().trim());
        b.setPhone(blankToNull(req.phone()));
        b.setBusinessName(req.businessName().trim());
        b.setBusinessType(req.businessType());
        b.setAddress(req.address().trim());
        b.setLat(req.lat());
        b.setLng(req.lng());
        return Mapper.businessProfile(b);
    }

    // ---------- push notifications

    @Transactional
    public void subscribePush(Long userId, PushSubscribeRequest req) {
        User user = loadUser(userId);
        List<PushSubscription> existing = pushSubscriptions.findByEndpoint(req.endpoint());
        if (existing.isEmpty()) {
            pushSubscriptions.save(new PushSubscription(user, req.endpoint(), req.keys().p256dh(), req.keys().auth()));
            return;
        }
        // Same device, maybe a different account logged in now -> move it to this user
        PushSubscription sub = existing.get(0);
        sub.setUser(user);
        sub.setP256dh(req.keys().p256dh());
        sub.setAuth(req.keys().auth());
        for (int i = 1; i < existing.size(); i++) {
            pushSubscriptions.delete(existing.get(i));
        }
    }

    @Transactional
    public void sendTestNotification(Long userId) {
        notifications.notify(loadUser(userId), NotificationType.ACCOUNT, "Notifications are working",
                "You'll get shift offers, bookings and reminders here, even when the app is closed.", "/", false);
    }

    @Transactional
    public void unsubscribePush(Long userId, String endpoint) {
        for (PushSubscription sub : pushSubscriptions.findByEndpoint(endpoint)) {
            if (sub.getUser().getId().equals(userId)) {
                pushSubscriptions.delete(sub);
            }
        }
    }

    private User loadUser(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private Student loadStudent(Long id) {
        return students.findById(id).orElseThrow(() -> ApiException.notFound("Student not found"));
    }

    private Business loadBusiness(Long id) {
        return businesses.findById(id).orElseThrow(() -> ApiException.notFound("Business not found"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
