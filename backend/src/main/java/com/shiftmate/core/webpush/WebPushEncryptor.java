package com.shiftmate.core.webpush;

import com.shiftmate.core.Crypto;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts a push message for a browser, following RFC 8291 (Message
 * Encryption for Web Push) with the "aes128gcm" content coding (RFC 8188).
 *
 * Steps:
 *  1. ECDH between a fresh server key pair and the browser's public key (p256dh)
 *  2. Mix in the browser's auth secret with HKDF to get the input key material
 *  3. Derive a 16-byte AES key and a 12-byte nonce from a random salt
 *  4. AES-128-GCM encrypt (plaintext + 0x02 padding delimiter)
 *  5. Prepend the header: salt | record size | key id length | server public key
 *
 * The push service (Google FCM, Mozilla, Apple) can't read the content;
 * only the user's browser can decrypt it.
 */
public final class WebPushEncryptor {

    private static final int RECORD_SIZE = 4096;
    private static final SecureRandom RANDOM = new SecureRandom();

    private WebPushEncryptor() {
    }

    public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return encrypt(plaintext, uaPublic, authSecret, EcKeys.generate(), salt);
    }

    /** Deterministic version (fixed server keys and salt), used by the RFC 8291 test. */
    public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret, KeyPair asKeys, byte[] salt) {
        if (plaintext.length > RECORD_SIZE - 16 - 1 - 86) {
            throw new IllegalArgumentException("Push payload too large");
        }
        try {
            ECPublicKey uaKey = EcKeys.fromUncompressed(uaPublic);
            byte[] asPublic = EcKeys.toUncompressed((ECPublicKey) asKeys.getPublic());

            KeyAgreement ka = KeyAgreement.getInstance("ECDH");
            ka.init(asKeys.getPrivate());
            ka.doPhase(uaKey, true);
            byte[] ecdhSecret = ka.generateSecret();

            // key_info = "WebPush: info" || 0x00 || ua_public || as_public
            byte[] keyInfo = concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[]{0},
                    uaPublic, asPublic);
            byte[] prkKey = Crypto.hmacSha256(authSecret, ecdhSecret);
            byte[] ikm = Crypto.hmacSha256(prkKey, concat(keyInfo, new byte[]{1}));

            byte[] prk = Crypto.hmacSha256(salt, ikm);
            byte[] cekInfo = concat("Content-Encoding: aes128gcm".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 1});
            byte[] nonceInfo = concat("Content-Encoding: nonce".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 1});
            byte[] cek = slice(Crypto.hmacSha256(prk, cekInfo), 16);
            byte[] nonce = slice(Crypto.hmacSha256(prk, nonceInfo), 12);

            byte[] padded = concat(plaintext, new byte[]{2});
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
            byte[] ciphertext = cipher.doFinal(padded);

            ByteBuffer header = ByteBuffer.allocate(16 + 4 + 1 + asPublic.length);
            header.put(salt).putInt(RECORD_SIZE).put((byte) asPublic.length).put(asPublic);
            return concat(header.array(), ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Push encryption failed", e);
        }
    }

    private static byte[] slice(byte[] in, int len) {
        byte[] out = new byte[len];
        System.arraycopy(in, 0, out, 0, len);
        return out;
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) {
            out.writeBytes(p);
        }
        return out.toByteArray();
    }
}
