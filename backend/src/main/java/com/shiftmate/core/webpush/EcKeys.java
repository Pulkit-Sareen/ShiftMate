package com.shiftmate.core.webpush;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;

/**
 * Helpers for P-256 (secp256r1) elliptic-curve keys in the raw formats the
 * Web Push standard uses: a 65-byte "uncompressed point" for public keys
 * (0x04 || X || Y) and the 32-byte secret number d for private keys.
 * Only the JDK's built-in crypto is used.
 */
public final class EcKeys {

    public static final ECParameterSpec P256 = loadParams();

    private EcKeys() {
    }

    private static ECParameterSpec loadParams() {
        try {
            AlgorithmParameters params = AlgorithmParameters.getInstance("EC");
            params.init(new ECGenParameterSpec("secp256r1"));
            return params.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("P-256 curve not available", e);
        }
    }

    public static KeyPair generate() {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
            gen.initialize(new ECGenParameterSpec("secp256r1"));
            return gen.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not generate EC key pair", e);
        }
    }

    public static byte[] toUncompressed(ECPublicKey key) {
        byte[] out = new byte[65];
        out[0] = 0x04;
        System.arraycopy(unsigned32(key.getW().getAffineX()), 0, out, 1, 32);
        System.arraycopy(unsigned32(key.getW().getAffineY()), 0, out, 33, 32);
        return out;
    }

    public static ECPublicKey fromUncompressed(byte[] bytes) {
        if (bytes == null || bytes.length != 65 || bytes[0] != 0x04) {
            throw new IllegalArgumentException("Expected a 65-byte uncompressed P-256 point");
        }
        byte[] x = new byte[32];
        byte[] y = new byte[32];
        System.arraycopy(bytes, 1, x, 0, 32);
        System.arraycopy(bytes, 33, y, 0, 32);
        try {
            ECPoint point = new ECPoint(new BigInteger(1, x), new BigInteger(1, y));
            return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid P-256 public key", e);
        }
    }

    public static ECPrivateKey privateFromRaw(byte[] d) {
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC")
                    .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, d), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid P-256 private key", e);
        }
    }

    public static byte[] rawPrivate(ECPrivateKey key) {
        return unsigned32(key.getS());
    }

    /** BigInteger -> exactly 32 bytes, big-endian, no sign byte. */
    static byte[] unsigned32(BigInteger n) {
        byte[] raw = n.toByteArray();
        byte[] out = new byte[32];
        if (raw.length > 32) {
            System.arraycopy(raw, raw.length - 32, out, 0, 32);
        } else {
            System.arraycopy(raw, 0, out, 32 - raw.length, raw.length);
        }
        return out;
    }
}
