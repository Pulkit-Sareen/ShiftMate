package com.shiftmate.core;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.Optional;

/**
 * Rotating check-in codes for a shift.
 *
 * Time is split into short windows (default 15 seconds). For each window we
 * sign "shiftId + window number" with a server secret (HMAC-SHA256):
 *
 *   QR token     SM1.{shiftId}.{window}.{signature}   - scanned by the student's phone
 *   Manual code  6 digits                             - typed in if the camera doesn't work
 *
 * Because the window changes every few seconds, a screenshot sent on WhatsApp
 * stops working almost immediately. The server never stores tokens; it just
 * recomputes the signature to check one.
 */
public final class QrTokenCodec {

    private static final String PREFIX = "SM1";

    private final byte[] secret;
    private final int periodSeconds;

    public QrTokenCodec(byte[] secret, int periodSeconds) {
        if (secret == null || secret.length < 16) {
            throw new IllegalArgumentException("QR secret must be at least 16 bytes");
        }
        if (periodSeconds < 5) {
            throw new IllegalArgumentException("period must be >= 5 seconds");
        }
        this.secret = secret.clone();
        this.periodSeconds = periodSeconds;
    }

    public int periodSeconds() {
        return periodSeconds;
    }

    public long window(Instant now) {
        return Math.floorDiv(now.getEpochSecond(), periodSeconds);
    }

    public long secondsLeft(Instant now) {
        return periodSeconds - Math.floorMod(now.getEpochSecond(), periodSeconds);
    }

    public String token(long shiftId, long window) {
        return PREFIX + "." + shiftId + "." + window + "." + signature(shiftId, window);
    }

    public String code(long shiftId, long window) {
        byte[] h = Crypto.hmacSha256(secret, "code:" + shiftId + ":" + window);
        // Dynamic truncation, same idea as Google Authenticator (RFC 4226)
        int offset = h[h.length - 1] & 0x0f;
        int bin = ByteBuffer.wrap(h, offset, 4).getInt() & 0x7fffffff;
        return String.format("%06d", bin % 1_000_000);
    }

    /**
     * Checks a scanned token. Accepts the current window and up to {@code graceWindows}
     * previous ones (to allow for slow phones / network lag).
     *
     * @return the shift id if valid
     */
    public Optional<Long> verifyToken(String token, Instant now, int graceWindows) {
        if (token == null) {
            return Optional.empty();
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return Optional.empty();
        }
        long shiftId;
        long window;
        try {
            shiftId = Long.parseLong(parts[1]);
            window = Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        long current = window(now);
        if (window > current || window < current - graceWindows) {
            return Optional.empty();
        }
        if (!Crypto.constantTimeEquals(signature(shiftId, window), parts[3])) {
            return Optional.empty();
        }
        return Optional.of(shiftId);
    }

    public boolean verifyCode(long shiftId, String code, Instant now, int graceWindows) {
        if (code == null || !code.trim().matches("\\d{6}")) {
            return false;
        }
        long current = window(now);
        for (long w = current; w >= current - graceWindows; w--) {
            if (Crypto.constantTimeEquals(code(shiftId, w), code.trim())) {
                return true;
            }
        }
        return false;
    }

    private String signature(long shiftId, long window) {
        byte[] h = Crypto.hmacSha256(secret, "qr:" + shiftId + ":" + window);
        byte[] first16 = new byte[16];
        System.arraycopy(h, 0, first16, 0, 16);
        return Crypto.b64url(first16);
    }
}
