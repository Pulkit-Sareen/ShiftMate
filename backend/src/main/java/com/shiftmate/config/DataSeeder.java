package com.shiftmate.config;

import com.shiftmate.domain.Admin;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.AvailabilityWindow;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.BusinessType;
import com.shiftmate.domain.JobRole;
import com.shiftmate.domain.Notification;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Payment;
import com.shiftmate.domain.PaymentStatus;
import com.shiftmate.domain.Rating;
import com.shiftmate.domain.Shift;
import com.shiftmate.domain.ShiftStatus;
import com.shiftmate.domain.Student;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.AvailabilityRepository;
import com.shiftmate.repository.NotificationRepository;
import com.shiftmate.repository.PaymentRepository;
import com.shiftmate.repository.RatingRepository;
import com.shiftmate.repository.ShiftRepository;
import com.shiftmate.repository.UserRepository;
import com.shiftmate.service.MatchingService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills an empty database with realistic demo data around Patiala so the app
 * can be shown immediately. All times are relative to "now", so the demo
 * always has upcoming shifts. Every demo account uses the password "password123".
 *
 * Turn off with SEED_DEMO_DATA=false. To re-seed, drop the database.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    public static final String DEMO_PASSWORD = "password123";

    private final AppProperties props;
    private final UserRepository users;
    private final ShiftRepository shifts;
    private final ApplicationRepository applications;
    private final PaymentRepository payments;
    private final RatingRepository ratings;
    private final AvailabilityRepository availability;
    private final NotificationRepository notifications;
    private final MatchingService matching;
    private final PasswordEncoder encoder;

    private String passwordHash;

    public DataSeeder(AppProperties props, UserRepository users, ShiftRepository shifts,
                      ApplicationRepository applications, PaymentRepository payments, RatingRepository ratings,
                      AvailabilityRepository availability, NotificationRepository notifications,
                      MatchingService matching, PasswordEncoder encoder) {
        this.props = props;
        this.users = users;
        this.shifts = shifts;
        this.applications = applications;
        this.payments = payments;
        this.ratings = ratings;
        this.availability = availability;
        this.notifications = notifications;
        this.matching = matching;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!props.seedDemoData() || users.count() > 0) {
            return;
        }
        passwordHash = encoder.encode(DEMO_PASSWORD);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        // ---------------- accounts
        Admin admin = new Admin();
        admin.setName("ShiftMate Admin");
        admin.setEmail("admin@shiftmate.app");
        admin.setPhone("98000 00000");
        admin.setPasswordHash(passwordHash);
        users.save(admin);

        Business royal = business("Rajesh Malhotra", "hotel@shiftmate.app", "98140 11111", "The Royal Residency",
                BusinessType.HOTEL, "The Mall, Patiala", 30.3330, 76.4020, true, 4.6, 12);
        Business spice = business("Anita Kapoor", "restaurant@shiftmate.app", "98140 33333", "Spice Route Kitchen",
                BusinessType.RESTAURANT, "Leela Bhawan Market, Patiala", 30.3399, 76.3935, true, 4.4, 9);
        Business skyline = business("Vikram Sethi", "bar@shiftmate.app", "98140 44444", "Skyline Lounge",
                BusinessType.BAR, "Bhupindra Road, Patiala", 30.3445, 76.3990, true, 4.2, 7);
        Business events = business("Meera Joshi", "events@shiftmate.app", "98140 55555", "Grand Celebrations Events",
                BusinessType.EVENT_ORGANISER, "Sirhind Road, Patiala", 30.3620, 76.4110, true, 4.8, 15);
        business("Arjun Bedi", "cafe@shiftmate.app", "98140 66666", "New Moon Cafe",
                BusinessType.CAFE, "Urban Estate Phase 2, Patiala", 30.3260, 76.3780, false, 0, 0);

        Student aman = student("Aman Sharma", "student@shiftmate.app", "98765 43210",
                "Thapar Institute of Engineering and Technology", 30.3552, 76.3660, 8,
                Set.of(JobRole.SERVER, JobRole.EVENT_STAFF), "Rakesh Sharma (father)", "98140 22222",
                6, 0, 0, 1, 4.7, 6);
        Student priya = student("Priya Verma", "priya@shiftmate.app", "98765 11111", "Punjabi University",
                30.3570, 76.4480, 10, Set.of(JobRole.HOST, JobRole.RECEPTION), "Sunita Verma (mother)", "98140 77777",
                9, 0, 0, 0, 4.9, 9);
        Student rohit = student("Rohit Singh", "rohit@shiftmate.app", "98765 22222",
                "Thapar Institute of Engineering and Technology", 30.3540, 76.3700, 10,
                Set.of(JobRole.SERVER, JobRole.KITCHEN_HELPER), "Gurpreet Singh (brother)", "98140 88888",
                4, 2, 1, 1, 3.6, 4);
        Student simran = student("Simran Kaur", "simran@shiftmate.app", "98765 33333", "Multani Mal Modi College",
                30.3380, 76.3870, 6, Set.of(JobRole.HOST, JobRole.CASHIER), "Harjit Kaur (mother)", "98140 99999",
                0, 0, 0, 0, 0, 0);
        Student karan = student("Karan Mehta", "karan@shiftmate.app", "98765 44444", "Government Mohindra College",
                30.3360, 76.3990, 10, Set.of(JobRole.KITCHEN_HELPER, JobRole.CLEANING), "Sanjay Mehta (father)",
                "98141 00000", 3, 0, 0, 0, 4.3, 3);
        Student neha = student("Neha Gupta", "neha@shiftmate.app", "98765 55555",
                "Thapar Institute of Engineering and Technology", 30.3560, 76.3640, 12,
                Set.of(JobRole.EVENT_STAFF, JobRole.SETUP_CREW), "Ritu Gupta (mother)", "98141 11111",
                5, 0, 0, 0, 4.6, 5);

        // ---------------- availability: every evening for the next week, plus a few daytime blocks
        for (Student s : new Student[]{aman, priya, rohit, simran, karan, neha}) {
            for (int d = 0; d < 7; d++) {
                LocalDateTime from = today.plusDays(d).atTime(17, 0);
                window(s, from, from.plusHours(9));
            }
        }
        for (Student s : new Student[]{aman, priya, karan, simran}) {
            window(s, today.plusDays(4).atTime(10, 0), today.plusDays(4).atTime(17, 0));
        }
        window(neha, today.plusDays(6).atTime(12, 0), today.plusDays(6).atTime(17, 0));
        window(karan, today.plusDays(6).atTime(12, 0), today.plusDays(6).atTime(17, 0));

        // ---------------- upcoming shifts
        Shift wedding = shift(events, "Wedding reception - serving staff", JobRole.SERVER,
                "Serve starters and dinner at a 300-guest wedding reception. Black trousers and white shirt. "
                        + "Dinner provided for staff. Pick-up from Thapar gate at 5:15 PM.",
                today.plusDays(1).atTime(18, 0), today.plusDays(2).atTime(0, 0), 1200, 4, 0, false);
        Shift hostNight = shift(skyline, "Friday night host / greeter", JobRole.HOST,
                "Welcome guests, manage the waiting list and seat tables. No alcohol service - drinks are served by "
                        + "licensed bar staff only.",
                today.plusDays(2).atTime(19, 0), today.plusDays(3).atTime(1, 0), 1000, 2, 70, true);
        shift(royal, "Banquet kitchen helper", JobRole.KITCHEN_HELPER,
                "Help the banquet kitchen with prep, plating and cleaning for a corporate dinner of 150 guests.",
                today.plusDays(3).atTime(17, 0), today.plusDays(3).atTime(23, 0), 900, 2, 0, false);
        Shift brunch = shift(spice, "Weekend brunch servers", JobRole.SERVER,
                "Take orders and serve tables during the Sunday brunch rush. Training given on arrival.",
                today.plusDays(4).atTime(11, 0), today.plusDays(4).atTime(16, 0), 700, 3, 0, true);
        shift(royal, "Night reception desk assistant", JobRole.RECEPTION,
                "Assist the night manager with late check-ins and guest calls. Good spoken English needed.",
                today.plusDays(5).atTime(22, 0), today.plusDays(6).atTime(6, 0), 1100, 1, 75, false);
        shift(events, "Birthday party setup crew", JobRole.SETUP_CREW,
                "Set up decor, tables and the stage for a large birthday party, then help pack up.",
                today.plusDays(6).atTime(14, 0), today.plusDays(6).atTime(20, 0), 800, 5, 0, false);

        // A shift starting in ~30 minutes so QR check-in can be demoed right away
        LocalDateTime demoStart = now.truncatedTo(ChronoUnit.HOURS)
                .plusMinutes(((now.getMinute() / 5) + 1) * 5L + 30);
        Shift dinner = shift(spice, "Dinner rush - servers (check-in demo)", JobRole.SERVER,
                "Evening dinner service. Use this shift to try the live QR check-in.",
                demoStart, demoStart.plusHours(4), 800, 2, 0, false);
        window(aman, demoStart.minusHours(1), demoStart.plusHours(5));

        // ---------------- applications and bookings on upcoming shifts
        apply(wedding, priya, ApplicationStatus.APPLIED);
        apply(wedding, rohit, ApplicationStatus.APPLIED);
        apply(wedding, karan, ApplicationStatus.APPLIED);
        book(wedding, neha, PaymentStatus.FUNDED);
        book(hostNight, priya, PaymentStatus.PENDING);
        apply(brunch, simran, ApplicationStatus.APPLIED);
        book(dinner, aman, PaymentStatus.FUNDED);

        // ---------------- history: completed shifts with ratings and one no-show
        Shift diwali = pastShift(events, "Diwali party - event staff", JobRole.EVENT_STAFF,
                today.minusDays(5).atTime(18, 0), today.minusDays(5).atTime(23, 0), 1100, 3);
        Application a1 = completed(diwali, aman);
        Application a2 = completed(diwali, neha);
        completed(diwali, karan);
        ratings.save(dated(new Rating(a1, events, aman, 5, "Very professional and great with guests."), diwali));
        ratings.save(dated(new Rating(a1, aman, events, 5, "Well organised, dinner provided and paid on time."), diwali));
        ratings.save(dated(new Rating(a2, events, neha, 4, "Hard working, a little late from the break."), diwali));
        ratings.save(dated(new Rating(a2, neha, events, 5, "Lovely team to work with."), diwali));

        Shift conference = pastShift(royal, "Conference lunch service", JobRole.SERVER,
                today.minusDays(8).atTime(11, 0), today.minusDays(8).atTime(16, 0), 700, 2);
        completed(conference, aman);
        Application missed = new Application(conference, rohit);
        missed.forceStatus(ApplicationStatus.NO_SHOW);
        missed.setMatchScore(64);
        missed.setAppliedAt(conference.getStartAt().minusDays(3));
        missed.setDecidedAt(conference.getStartAt().minusDays(2));
        applications.save(missed);
        Payment refunded = new Payment(missed, conference.getPay());
        refunded.setStatus(PaymentStatus.REFUNDED);
        refunded.setCreatedAt(conference.getStartAt().minusDays(2));
        refunded.setRefundedAt(conference.getEndAt().plusHours(1));
        payments.save(refunded);

        // ---------------- a few notifications so the bell isn't empty
        notifications.save(new Notification(aman, NotificationType.WELCOME, "Welcome to ShiftMate!",
                "Your profile is set up. Check the recommended shifts on your home screen.", "/student"));
        notifications.save(new Notification(aman, NotificationType.ACCEPTED, "You're booked: " + dinner.getTitle(),
                "Spice Route Kitchen - starts soon. Scan the QR code at the venue to check in.", "/student/my-shifts"));
        notifications.save(new Notification(events, NotificationType.APPLICATION_RECEIVED,
                "New applicant: Priya Verma", "Priya Verma applied for \"" + wedding.getTitle() + "\".",
                "/business/shifts/" + wedding.getId()));
        notifications.save(new Notification(admin, NotificationType.ACCOUNT, "New business to verify",
                "New Moon Cafe (cafe) is waiting for verification.", "/admin"));

        log.info("Demo data created. Log in with student@shiftmate.app / events@shiftmate.app / admin@shiftmate.app, "
                + "password: {}", DEMO_PASSWORD);
    }

    // ------------------------------------------------------------------ helpers

    private Business business(String owner, String email, String phone, String name, BusinessType type,
                              String address, double lat, double lng, boolean verified, double rating, int ratingCount) {
        Business b = new Business();
        b.setName(owner);
        b.setEmail(email);
        b.setPhone(phone);
        b.setPasswordHash(passwordHash);
        b.setBusinessName(name);
        b.setBusinessType(type);
        b.setAddress(address);
        b.setLat(lat);
        b.setLng(lng);
        b.setVerified(verified);
        b.setRatingAvg(rating);
        b.setRatingCount(ratingCount);
        return users.save(b);
    }

    private Student student(String name, String email, String phone, String college, double lat, double lng,
                            double maxKm, Set<JobRole> roles, String emergencyName, String emergencyPhone,
                            int completed, int noShows, int lateCancels, int lateCheckIns, double rating, int ratingCount) {
        Student s = new Student();
        s.setName(name);
        s.setEmail(email);
        s.setPhone(phone);
        s.setPasswordHash(passwordHash);
        s.setCollege(college);
        s.setHomeLat(lat);
        s.setHomeLng(lng);
        s.setMaxTravelKm(maxKm);
        s.setPreferredRoles(roles);
        s.setEmergencyContactName(emergencyName);
        s.setEmergencyContactPhone(emergencyPhone);
        s.setCompletedShifts(completed);
        s.setNoShows(noShows);
        s.setLateCancellations(lateCancels);
        s.setLateCheckIns(lateCheckIns);
        s.setRatingAvg(rating);
        s.setRatingCount(ratingCount);
        s.recomputeReliability();
        return users.save(s);
    }

    private void window(Student s, LocalDateTime from, LocalDateTime to) {
        availability.save(new AvailabilityWindow(s, from, to));
    }

    private Shift shift(Business b, String title, JobRole role, String description, LocalDateTime start,
                        LocalDateTime end, int pay, int slots, int minReliability, boolean instantBook) {
        Shift s = new Shift(b);
        s.setTitle(title);
        s.setJobRole(role);
        s.setDescription(description);
        s.setStartAt(start);
        s.setEndAt(end);
        s.setPay(BigDecimal.valueOf(pay));
        s.setSlots(slots);
        s.setMinReliability(minReliability);
        s.setInstantBook(instantBook);
        s.setAutoReplace(true);
        s.setAddress(b.getAddress());
        s.setLat(b.getLat());
        s.setLng(b.getLng());
        return shifts.save(s);
    }

    private Shift pastShift(Business b, String title, JobRole role, LocalDateTime start, LocalDateTime end,
                            int pay, int slots) {
        Shift s = shift(b, title, role, "Completed shift.", start, end, pay, slots, 0, false);
        s.moveTo(ShiftStatus.IN_PROGRESS);
        s.moveTo(ShiftStatus.COMPLETED);
        return s;
    }

    private Application apply(Shift shift, Student student, ApplicationStatus status) {
        Application a = new Application(shift, student);
        a.forceStatus(status);
        a.setMatchScore(matching.evaluate(student, shift, true).score());
        a.setAppliedAt(LocalDateTime.now().minusHours(3));
        return applications.save(a);
    }

    private void book(Shift shift, Student student, PaymentStatus paymentStatus) {
        Application a = apply(shift, student, ApplicationStatus.ACCEPTED);
        a.setDecidedAt(LocalDateTime.now().minusHours(2));
        shift.setFilledCount(shift.getFilledCount() + 1);
        Payment p = new Payment(a, shift.getPay());
        p.setStatus(paymentStatus);
        if (paymentStatus == PaymentStatus.FUNDED) {
            p.setGatewayOrderId("demo_order_seed_" + a.getId());
            p.setGatewayPaymentId("demo_pay_seed_" + a.getId());
            p.setFundedAt(LocalDateTime.now().minusHours(1));
        }
        payments.save(p);
    }

    private Application completed(Shift shift, Student student) {
        Application a = new Application(shift, student);
        a.forceStatus(ApplicationStatus.COMPLETED);
        a.setMatchScore(80 + (int) (student.getId() % 15));
        a.setAppliedAt(shift.getStartAt().minusDays(3));
        a.setDecidedAt(shift.getStartAt().minusDays(2));
        a.setCheckInAt(shift.getStartAt().minusMinutes(8));
        a.setCheckOutAt(shift.getEndAt().plusMinutes(5));
        a.setCheckInDistanceM(40.0);
        a.setReminderSent(true);
        applications.save(a);
        shift.setFilledCount(shift.getFilledCount() + 1);

        Payment p = new Payment(a, shift.getPay());
        p.setStatus(PaymentStatus.RELEASED);
        p.setCreatedAt(shift.getStartAt().minusDays(2));
        p.setGatewayOrderId("demo_order_seed_" + a.getId());
        p.setGatewayPaymentId("demo_pay_seed_" + a.getId());
        p.setFundedAt(shift.getStartAt().minusDays(1));
        p.setReleasedAt(shift.getEndAt().plusMinutes(5));
        payments.save(p);
        return a;
    }

    private static Rating dated(Rating r, Shift shift) {
        r.setCreatedAt(shift.getEndAt().plusHours(1));
        return r;
    }
}
