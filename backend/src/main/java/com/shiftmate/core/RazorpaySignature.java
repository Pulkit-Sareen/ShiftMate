package com.shiftmate.core;

/**
 * Razorpay sends back razorpay_order_id, razorpay_payment_id and
 * razorpay_signature after a payment. The signature must equal
 * HMAC_SHA256(order_id + "|" + payment_id, key_secret) in hex.
 * Checking it on the server proves the payment really came from Razorpay.
 */
public final class RazorpaySignature {

    private RazorpaySignature() {
    }

    public static String sign(String orderId, String paymentId, String keySecret) {
        return Crypto.hex(Crypto.hmacSha256(keySecret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                orderId + "|" + paymentId));
    }

    public static boolean verify(String orderId, String paymentId, String signature, String keySecret) {
        if (orderId == null || paymentId == null || signature == null || keySecret == null) {
            return false;
        }
        return Crypto.constantTimeEquals(sign(orderId, paymentId, keySecret), signature.toLowerCase());
    }
}
