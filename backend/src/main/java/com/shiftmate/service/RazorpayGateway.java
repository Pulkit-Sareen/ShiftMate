package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import com.shiftmate.exception.ApiException;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Talks to Razorpay's REST API (test mode keys work without any real money).
 * Docs: https://razorpay.com/docs/api/orders/create/
 */
@Component
public class RazorpayGateway {

    private final AppProperties props;

    public RazorpayGateway(AppProperties props) {
        this.props = props;
    }

    /** Creates a Razorpay order and returns its id (e.g. "order_Nx3..."). */
    public String createOrder(long amountPaise, String receipt) {
        AppProperties.Payment cfg = props.payment();
        if (isBlank(cfg.razorpayKeyId()) || isBlank(cfg.razorpayKeySecret())) {
            throw ApiException.badRequest("Razorpay keys are not set on the server (RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET)");
        }
        RestClient client = RestClient.builder()
                .baseUrl("https://api.razorpay.com/v1")
                .defaultHeaders(h -> h.setBasicAuth(cfg.razorpayKeyId(), cfg.razorpayKeySecret()))
                .build();
        try {
            Map<String, Object> response = client.post()
                    .uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amountPaise, "currency", "INR", "receipt", receipt))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {
                    });
            if (response == null || response.get("id") == null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Razorpay did not return an order id");
            }
            return String.valueOf(response.get("id"));
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not create the Razorpay order. Check your keys.");
        }
    }

    public String keyId() {
        return props.payment().razorpayKeyId();
    }

    public String keySecret() {
        return props.payment().razorpayKeySecret();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
