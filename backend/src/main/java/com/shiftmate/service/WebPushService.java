package com.shiftmate.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiftmate.config.AppProperties;
import com.shiftmate.core.Crypto;
import com.shiftmate.core.webpush.EcKeys;
import com.shiftmate.core.webpush.Vapid;
import com.shiftmate.core.webpush.WebPushEncryptor;
import com.shiftmate.domain.AppSetting;
import com.shiftmate.domain.PushSubscription;
import com.shiftmate.repository.AppSettingRepository;
import com.shiftmate.repository.PushSubscriptionRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends push notifications to phones/laptops that installed the app and
 * allowed notifications - even when the app is closed.
 *
 * Uses the standard Web Push protocol (works with Chrome/Android via Google FCM,
 * Firefox, Edge and Safari/iOS 16.4+ for home-screen apps). The encryption and
 * VAPID signing are in com.shiftmate.core.webpush and use only the JDK.
 */
@Service
public class WebPushService {

    private static final Logger log = LoggerFactory.getLogger(WebPushService.class);
    private static final String PUBLIC_KEY_SETTING = "vapid.public";
    private static final String PRIVATE_KEY_SETTING = "vapid.private";

    private final PushSubscriptionRepository subscriptions;
    private final AppSettingRepository settings;
    private final AppProperties props;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private volatile byte[] publicKey;
    private volatile ECPrivateKey privateKey;

    public WebPushService(PushSubscriptionRepository subscriptions, AppSettingRepository settings,
                          AppProperties props, ObjectMapper objectMapper) {
        this.subscriptions = subscriptions;
        this.settings = settings;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    /** Public key the browser needs when subscribing (base64url, 65-byte uncompressed point). */
    public String publicKey() {
        ensureKeys();
        return Crypto.b64url(publicKey);
    }

    @Async
    public void sendToUser(Long userId, String title, String body, String link) {
        List<PushSubscription> subs = subscriptions.findForUser(userId);
        if (subs.isEmpty()) {
            return;
        }
        ensureKeys();
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("body", body == null ? "" : body);
        payload.put("url", link == null ? "/" : link);
        byte[] json;
        try {
            json = objectMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            return;
        }
        for (PushSubscription sub : subs) {
            send(sub, json);
        }
    }

    private void send(PushSubscription sub, byte[] payload) {
        try {
            byte[] body = WebPushEncryptor.encrypt(payload, Crypto.fromB64url(sub.getP256dh()),
                    Crypto.fromB64url(sub.getAuth()));
            String auth = Vapid.authorizationHeader(sub.getEndpoint(), props.push().subject(), publicKey, privateKey,
                    Instant.now());
            HttpRequest request = HttpRequest.newBuilder(URI.create(sub.getEndpoint()))
                    .timeout(Duration.ofSeconds(15))
                    .header("TTL", "86400")
                    .header("Urgency", "high")
                    .header("Content-Type", "application/octet-stream")
                    .header("Content-Encoding", "aes128gcm")
                    .header("Authorization", auth)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 404 || status == 410) {
                // The user uninstalled the app or turned notifications off
                subscriptions.delete(sub);
            } else if (status >= 400) {
                log.warn("Push to {} failed with {}: {}", shorten(sub.getEndpoint()), status, response.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("Push to {} failed: {}", shorten(sub.getEndpoint()), e.getMessage());
        }
    }

    private synchronized void ensureKeys() {
        if (publicKey != null && privateKey != null) {
            return;
        }
        String pub = props.push().vapidPublicKey();
        String priv = props.push().vapidPrivateKey();
        if (isBlank(pub) || isBlank(priv)) {
            pub = settings.findById(PUBLIC_KEY_SETTING).map(AppSetting::getSettingValue).orElse(null);
            priv = settings.findById(PRIVATE_KEY_SETTING).map(AppSetting::getSettingValue).orElse(null);
        }
        if (isBlank(pub) || isBlank(priv)) {
            KeyPair kp = EcKeys.generate();
            pub = Crypto.b64url(EcKeys.toUncompressed((ECPublicKey) kp.getPublic()));
            priv = Crypto.b64url(EcKeys.rawPrivate((ECPrivateKey) kp.getPrivate()));
            settings.save(new AppSetting(PUBLIC_KEY_SETTING, pub));
            settings.save(new AppSetting(PRIVATE_KEY_SETTING, priv));
            log.info("Generated new VAPID keys for push notifications");
        }
        this.publicKey = Crypto.fromB64url(pub);
        this.privateKey = EcKeys.privateFromRaw(Crypto.fromB64url(priv));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String shorten(String endpoint) {
        return endpoint.length() > 60 ? endpoint.substring(0, 60) + "..." : endpoint;
    }
}
