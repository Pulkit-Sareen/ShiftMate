package com.shiftmate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** All "app.*" settings from application.yml, in one typed object. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        boolean seedDemoData,
        String corsOrigins,
        String mailFrom,
        Jwt jwt,
        Qr qr,
        Matching matching,
        Payment payment,
        Push push) {

    public record Jwt(String secret, int expiryHours) {
    }

    public record Qr(String secret, int periodSeconds, int graceWindows, int checkinRadiusMeters,
                     int checkinOpensMinutesBefore, int lateAfterMinutes, boolean enforceLocation) {
    }

    public record Matching(int offerMinutes, int maxOffersPerShift, int lateCancelHours,
                           int instantBookMinScore, int notifyMinScore) {
    }

    public record Payment(String mode, String razorpayKeyId, String razorpayKeySecret) {
        public boolean isRazorpay() {
            return "razorpay".equalsIgnoreCase(mode);
        }
    }

    public record Push(String subject, String vapidPublicKey, String vapidPrivateKey) {
    }
}
