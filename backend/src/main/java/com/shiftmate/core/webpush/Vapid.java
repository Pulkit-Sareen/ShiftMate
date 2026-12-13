package com.shiftmate.core.webpush;

import com.shiftmate.core.Crypto;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.time.Instant;

/**
 * VAPID (RFC 8292): proves to the push service that the push came from our
 * server. We send a short-lived JWT signed with ES256 (ECDSA P-256 + SHA-256)
 * plus our public key in the Authorization header.
 */
public final class Vapid {

    private Vapid() {
    }

    public static String audienceOf(String endpoint) {
        URI uri = URI.create(endpoint);
        String aud = uri.getScheme() + "://" + uri.getHost();
        if (uri.getPort() != -1) {
            aud += ":" + uri.getPort();
        }
        return aud;
    }

    public static String jwt(String audience, String subject, long expEpochSeconds, ECPrivateKey key) {
        String header = Crypto.b64url("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        String claims = "{\"aud\":\"" + escape(audience) + "\",\"exp\":" + expEpochSeconds
                + ",\"sub\":\"" + escape(subject) + "\"}";
        String payload = Crypto.b64url(claims.getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;
        try {
            // P1363 format = raw R||S (64 bytes), which is what JWS ES256 expects
            Signature sig = Signature.getInstance("SHA256withECDSAinP1363Format");
            sig.initSign(key);
            sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + Crypto.b64url(sig.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not sign VAPID token", e);
        }
    }

    public static String authorizationHeader(String endpoint, String subject, byte[] publicKeyUncompressed,
                                             ECPrivateKey privateKey, Instant now) {
        long exp = now.getEpochSecond() + 12 * 60 * 60;
        String token = jwt(audienceOf(endpoint), subject, exp, privateKey);
        return "vapid t=" + token + ", k=" + Crypto.b64url(publicKeyUncompressed);
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
