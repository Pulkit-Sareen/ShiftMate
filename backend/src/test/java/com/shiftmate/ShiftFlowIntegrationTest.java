package com.shiftmate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiftmate.domain.Admin;
import com.shiftmate.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * End-to-end tests through the real REST API with an in-memory H2 database:
 * register -> verify -> post shift -> apply -> accept -> pay -> QR check-in/out -> rate.
 */
@SpringBootTest(properties = {"app.seed-demo-data=false", "app.scheduler-enabled=false"})
@ActiveProfiles("h2")
@AutoConfigureMockMvc
class ShiftFlowIntegrationTest {

    private static final double VENUE_LAT = 30.3399;
    private static final double VENUE_LNG = 76.3935;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder encoder;

    @Test
    void fullShiftLifecycle() throws Exception {
        String admin = adminToken();
        JsonNode biz = registerBusiness();
        String bizToken = biz.get("token").asText();
        long bizId = biz.get("me").get("id").asLong();

        // Unverified businesses can't post
        call("POST", "/api/business/shifts", bizToken, shiftBody(20, 1), 403);
        call("POST", "/api/admin/businesses/" + bizId + "/verify", admin, map("verified", true), 200);
        long shiftId = call("POST", "/api/business/shifts", bizToken, shiftBody(20, 1), 201).get("id").asLong();

        String student = registerStudent("Asha");
        call("PUT", "/api/student/profile", student, profileBody("Asha"), 200);

        // Security: wrong role and no token
        call("GET", "/api/business/shifts", student, null, 403);
        call("GET", "/api/student/profile", null, null, 401);

        JsonNode app = call("POST", "/api/student/shifts/" + shiftId + "/apply", student, null, 200);
        assertEquals("APPLIED", app.get("status").asText());
        long appId = app.get("id").asLong();
        call("POST", "/api/student/shifts/" + shiftId + "/apply", student, null, 409);

        JsonNode accepted = call("POST", "/api/business/applications/" + appId + "/accept", bizToken, null, 200);
        assertEquals("ACCEPTED", accepted.get("status").asText());

        // Business pays (demo gateway) -> money is held
        long paymentId = call("GET", "/api/business/payments", bizToken, null, 200).get(0).get("id").asLong();
        call("POST", "/api/business/payments/" + paymentId + "/order", bizToken, null, 200);
        JsonNode funded = call("POST", "/api/business/payments/" + paymentId + "/verify", bizToken, map(), 200);
        assertEquals("FUNDED", funded.get("status").asText());

        // Live QR on the business screen
        JsonNode qr = call("GET", "/api/business/shifts/" + shiftId + "/qr", bizToken, null, 200);
        String token = qr.get("token").asText();
        assertTrue(qr.get("imageBase64").asText().length() > 100);

        // Far from the venue -> refused; at the venue -> checked in
        call("POST", "/api/student/checkin", student, map("token", token, "lat", 30.70, "lng", 76.70), 400);
        JsonNode in = call("POST", "/api/student/checkin", student,
                map("token", token, "lat", VENUE_LAT + 0.0005, "lng", VENUE_LNG), 200);
        assertEquals("CHECKED_IN", in.get("status").asText());

        // Second scan (using the 6-digit code this time) -> checked out, money released
        JsonNode out = call("POST", "/api/student/checkin", student,
                map("code", qr.get("code").asText(), "applicationId", appId, "lat", VENUE_LAT, "lng", VENUE_LNG), 200);
        assertEquals("COMPLETED", out.get("status").asText());
        assertEquals("RELEASED", out.get("paymentStatus").asText());

        // Two-way ratings, only once each
        call("POST", "/api/ratings", student, map("applicationId", appId, "stars", 5, "comment", "Great team"), 201);
        call("POST", "/api/ratings", bizToken, map("applicationId", appId, "stars", 4), 201);
        call("POST", "/api/ratings", bizToken, map("applicationId", appId, "stars", 4), 409);

        JsonNode profile = call("GET", "/api/student/profile", student, null, 200);
        assertEquals(1, profile.get("completedShifts").asInt());
        assertEquals(1, profile.get("ratingCount").asInt());

        JsonNode earnings = call("GET", "/api/student/earnings", student, null, 200);
        assertEquals(0, new BigDecimal("900").compareTo(earnings.get("released").decimalValue()));

        JsonNode stats = call("GET", "/api/admin/stats", admin, null, 200);
        assertTrue(stats.get("students").asLong() >= 1);
    }

    @Test
    void lastSlotCannotBeBookedTwice() throws Exception {
        String admin = adminToken();
        JsonNode biz = registerBusiness();
        String bizToken = biz.get("token").asText();
        call("POST", "/api/admin/businesses/" + biz.get("me").get("id").asLong() + "/verify", admin,
                map("verified", true), 200);
        long shiftId = call("POST", "/api/business/shifts", bizToken, shiftBody(48 * 60, 1), 201).get("id").asLong();

        String s1 = registerStudent("Ravi");
        String s2 = registerStudent("Mohit");
        long a1 = call("POST", "/api/student/shifts/" + shiftId + "/apply", s1, null, 200).get("id").asLong();
        long a2 = call("POST", "/api/student/shifts/" + shiftId + "/apply", s2, null, 200).get("id").asLong();

        call("POST", "/api/business/applications/" + a1 + "/accept", bizToken, null, 200);
        call("POST", "/api/business/applications/" + a2 + "/accept", bizToken, null, 409);

        JsonNode detail = call("GET", "/api/business/shifts/" + shiftId, bizToken, null, 200);
        assertEquals(1, detail.get("shift").get("filledCount").asInt());
    }

    @Test
    void cancellationOffersTheSlotToTheNextStudent() throws Exception {
        String admin = adminToken();
        JsonNode biz = registerBusiness();
        String bizToken = biz.get("token").asText();
        call("POST", "/api/admin/businesses/" + biz.get("me").get("id").asLong() + "/verify", admin,
                map("verified", true), 200);
        long shiftId = call("POST", "/api/business/shifts", bizToken, shiftBody(48 * 60, 1), 201).get("id").asLong();

        String first = registerStudent("Kabir");
        String backup = registerStudent("Isha");
        call("PUT", "/api/student/profile", backup, profileBody("Isha"), 200);
        long firstApp = call("POST", "/api/student/shifts/" + shiftId + "/apply", first, null, 200).get("id").asLong();
        long backupApp = call("POST", "/api/student/shifts/" + shiftId + "/apply", backup, null, 200).get("id").asLong();
        call("POST", "/api/business/applications/" + firstApp + "/accept", bizToken, null, 200);

        // First student cancels two days before -> not a late cancellation
        JsonNode cancelled = call("POST", "/api/student/applications/" + firstApp + "/cancel", first, null, 200);
        assertEquals("CANCELLED", cancelled.get("status").asText());

        // The backup applicant automatically receives an offer
        JsonNode mine = call("GET", "/api/student/applications", backup, null, 200);
        assertEquals("OFFERED", mine.get(0).get("status").asText());

        JsonNode taken = call("POST", "/api/student/applications/" + backupApp + "/offer", backup,
                map("accept", true), 200);
        assertEquals("ACCEPTED", taken.get("status").asText());
    }

    // ------------------------------------------------------------------ helpers

    private JsonNode call(String method, String url, String token, Object body, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.request(HttpMethod.valueOf(method), url)
                .contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req.content(json.writeValueAsString(body));
        }
        MvcResult result = mvc.perform(req).andReturn();
        String content = result.getResponse().getContentAsString();
        assertEquals(expectedStatus, result.getResponse().getStatus(), method + " " + url + " -> " + content);
        return content.isEmpty() ? null : json.readTree(content);
    }

    private String adminToken() throws Exception {
        String email = "admin-" + UUID.randomUUID() + "@test.com";
        Admin admin = new Admin();
        admin.setName("Test Admin");
        admin.setEmail(email);
        admin.setPasswordHash(encoder.encode("secret123"));
        users.save(admin);
        return call("POST", "/api/auth/login", null, map("email", email, "password", "secret123"), 200)
                .get("token").asText();
    }

    private JsonNode registerBusiness() throws Exception {
        return call("POST", "/api/auth/register/business", null, map(
                "name", "Owner", "email", "biz-" + UUID.randomUUID() + "@test.com", "password", "secret123",
                "phone", "9800000000", "businessName", "Test Kitchen", "businessType", "RESTAURANT",
                "address", "Leela Bhawan, Patiala", "lat", VENUE_LAT, "lng", VENUE_LNG), 201);
    }

    private String registerStudent(String name) throws Exception {
        return call("POST", "/api/auth/register/student", null, map(
                "name", name, "email", name.toLowerCase() + "-" + UUID.randomUUID() + "@test.com",
                "password", "secret123", "college", "Thapar"), 201).get("token").asText();
    }

    private Map<String, Object> shiftBody(int startsInMinutes, int slots) {
        LocalDateTime start = LocalDateTime.now().plusMinutes(startsInMinutes).withNano(0);
        return map("title", "Dinner service", "jobRole", "SERVER", "description", "Test shift",
                "startAt", start.toString(), "endAt", start.plusHours(4).toString(), "pay", 900, "slots", slots,
                "minReliability", 0, "instantBook", false, "autoReplace", true, "lat", VENUE_LAT, "lng", VENUE_LNG);
    }

    private Map<String, Object> profileBody(String name) {
        return map("name", name, "phone", "9811111111", "college", "Thapar", "homeLat", VENUE_LAT + 0.01,
                "homeLng", VENUE_LNG, "maxTravelKm", 10, "preferredRoles", List.of("SERVER"),
                "emergencyContactName", "Parent", "emergencyContactPhone", "9822222222");
    }

    private static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            m.put((String) keyValues[i], keyValues[i + 1]);
        }
        return m;
    }
}
