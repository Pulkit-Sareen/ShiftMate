package com.shiftmate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shiftmate.core.webpush.EcKeys;
import com.shiftmate.core.webpush.Vapid;
import com.shiftmate.core.webpush.WebPushEncryptor;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class WebPushTest {

    /** Official example from RFC 8291, Section 5 / Appendix A. */
    @Test
    void encryptionMatchesRfc8291Example() {
        byte[] plaintext = "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8);
        byte[] asPublic = Crypto.fromB64url("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8");
        byte[] asPrivate = Crypto.fromB64url("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw");
        byte[] uaPublic = Crypto.fromB64url("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        byte[] salt = Crypto.fromB64url("DGv6ra1nlYgDCS1FRnbzlw");
        byte[] auth = Crypto.fromB64url("BTBZMqHH6r4Tts7J_aSIgg");

        KeyPair asKeys = new KeyPair(EcKeys.fromUncompressed(asPublic), EcKeys.privateFromRaw(asPrivate));
        byte[] body = WebPushEncryptor.encrypt(plaintext, uaPublic, auth, asKeys, salt);

        String expected = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";
        assertEquals(expected, Crypto.b64url(body));
    }

    @Test
    void keysRoundTrip() {
        KeyPair kp = EcKeys.generate();
        byte[] pub = EcKeys.toUncompressed((ECPublicKey) kp.getPublic());
        assertEquals(65, pub.length);
        assertEquals(kp.getPublic(), EcKeys.fromUncompressed(pub));
        byte[] d = EcKeys.rawPrivate((ECPrivateKey) kp.getPrivate());
        assertEquals(32, d.length);
        assertEquals(((ECPrivateKey) kp.getPrivate()).getS(), EcKeys.privateFromRaw(d).getS());
    }

    @Test
    void vapidTokenIsAValidEs256Jwt() throws Exception {
        KeyPair kp = EcKeys.generate();
        String header = Vapid.authorizationHeader("https://fcm.googleapis.com/fcm/send/abc123",
                "mailto:admin@shiftmate.app",
                EcKeys.toUncompressed((ECPublicKey) kp.getPublic()), (ECPrivateKey) kp.getPrivate(),
                Instant.parse("2026-11-20T10:00:00Z"));
        assertTrue(header.startsWith("vapid t="));

        String jwt = header.substring("vapid t=".length(), header.indexOf(", k="));
        String[] parts = jwt.split("\\.");
        assertEquals(3, parts.length);
        String claims = new String(Crypto.fromB64url(parts[1]), StandardCharsets.UTF_8);
        assertTrue(claims.contains("\"aud\":\"https://fcm.googleapis.com\""), claims);

        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(kp.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertTrue(verifier.verify(Crypto.fromB64url(parts[2])));
    }
}
