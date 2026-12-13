package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import com.shiftmate.core.RazorpaySignature;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Payment;
import com.shiftmate.domain.PaymentStatus;
import com.shiftmate.domain.Shift;
import com.shiftmate.dto.Requests.PaymentVerifyRequest;
import com.shiftmate.dto.Responses.EarningsDto;
import com.shiftmate.dto.Responses.PaymentDto;
import com.shiftmate.dto.Responses.PaymentOrderDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Payment tracking, escrow style:
 *   booking created  -> PENDING
 *   business pays    -> FUNDED   (money held, student can see it's secured)
 *   student checks out -> RELEASED
 *   cancelled / no-show -> REFUNDED (or CANCELLED if nothing was paid)
 *
 * PAYMENT_MODE=demo simulates the gateway so the full flow works offline.
 * PAYMENT_MODE=razorpay uses real Razorpay checkout (test keys = no real money).
 */
@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final RazorpayGateway gateway;
    private final NotificationService notifications;
    private final AppProperties props;

    public PaymentService(PaymentRepository payments, RazorpayGateway gateway, NotificationService notifications,
                          AppProperties props) {
        this.payments = payments;
        this.gateway = gateway;
        this.notifications = notifications;
        this.props = props;
    }

    @Transactional
    public Payment createFor(Application app) {
        return payments.findForApplication(app.getId())
                .orElseGet(() -> payments.save(new Payment(app, app.getShift().getPay())));
    }

    @Transactional
    public void releaseFor(Application app) {
        payments.findForApplication(app.getId()).ifPresent(p -> {
            if (p.getStatus() == PaymentStatus.FUNDED) {
                release(p);
            } else if (p.getStatus() == PaymentStatus.PENDING) {
                Shift s = app.getShift();
                notifications.notify(s.getBusiness(), NotificationType.PAYMENT, "Payment due for " + app.getStudent().getName(),
                        app.getStudent().getName() + " completed \"" + s.getTitle() + "\". Please pay "
                                + Fmt.inr(p.getAmount()) + ".", "/business/payments", true);
            }
        });
    }

    @Transactional
    public void refundFor(Application app) {
        payments.findForApplication(app.getId()).ifPresent(p -> {
            if (p.getStatus() == PaymentStatus.FUNDED) {
                p.setStatus(PaymentStatus.REFUNDED);
                p.setRefundedAt(LocalDateTime.now());
                notifications.notify(app.getShift().getBusiness(), NotificationType.PAYMENT,
                        Fmt.inr(p.getAmount()) + " refunded",
                        "The payment for " + app.getStudent().getName() + " (" + app.getShift().getTitle()
                                + ") was refunded to you.", "/business/payments", false);
            } else if (p.getStatus() == PaymentStatus.PENDING) {
                p.setStatus(PaymentStatus.CANCELLED);
            }
        });
    }

    @Transactional(readOnly = true)
    public List<PaymentDto> forBusiness(Long businessId) {
        return payments.findForBusiness(businessId).stream().map(Mapper::payment).toList();
    }

    @Transactional(readOnly = true)
    public EarningsDto earnings(Long studentId) {
        List<Payment> mine = payments.findForStudent(studentId);
        BigDecimal released = BigDecimal.ZERO;
        BigDecimal upcoming = BigDecimal.ZERO;
        for (Payment p : mine) {
            if (p.getStatus() == PaymentStatus.RELEASED) {
                released = released.add(p.getAmount());
            } else if (p.getStatus() == PaymentStatus.FUNDED || p.getStatus() == PaymentStatus.PENDING) {
                upcoming = upcoming.add(p.getAmount());
            }
        }
        return new EarningsDto(released, upcoming, mine.stream().map(Mapper::payment).toList());
    }

    @Transactional
    public PaymentOrderDto createOrder(Long businessId, Long paymentId) {
        Payment p = loadForBusiness(businessId, paymentId);
        if (p.getStatus() != PaymentStatus.PENDING) {
            throw ApiException.badRequest("This payment is already " + p.getStatus().name().toLowerCase());
        }
        Shift s = p.getApplication().getShift();
        long paise = p.getAmount().movePointRight(2).longValue();
        String description = s.getTitle() + " - " + p.getApplication().getStudent().getName();
        if (props.payment().isRazorpay()) {
            String orderId = gateway.createOrder(paise, "pay_" + p.getId());
            p.setGatewayOrderId(orderId);
            return new PaymentOrderDto(p.getId(), "RAZORPAY", gateway.keyId(), orderId, paise, "INR",
                    s.getBusiness().getBusinessName(), description);
        }
        String demoOrder = "demo_order_" + p.getId();
        p.setGatewayOrderId(demoOrder);
        return new PaymentOrderDto(p.getId(), "DEMO", null, demoOrder, paise, "INR",
                s.getBusiness().getBusinessName(), description);
    }

    @Transactional
    public PaymentDto verify(Long businessId, Long paymentId, PaymentVerifyRequest req) {
        Payment p = loadForBusiness(businessId, paymentId);
        if (p.getStatus() != PaymentStatus.PENDING) {
            throw ApiException.badRequest("This payment is already " + p.getStatus().name().toLowerCase());
        }
        if (props.payment().isRazorpay()) {
            boolean ok = req != null && p.getGatewayOrderId() != null
                    && p.getGatewayOrderId().equals(req.razorpayOrderId())
                    && RazorpaySignature.verify(req.razorpayOrderId(), req.razorpayPaymentId(),
                    req.razorpaySignature(), gateway.keySecret());
            if (!ok) {
                throw ApiException.badRequest("Payment verification failed. If money was deducted, it will be auto-refunded by Razorpay.");
            }
            p.setGatewayPaymentId(req.razorpayPaymentId());
        } else {
            if (p.getGatewayOrderId() == null) {
                p.setGatewayOrderId("demo_order_" + p.getId());
            }
            p.setGatewayPaymentId("demo_pay_" + UUID.randomUUID().toString().substring(0, 8));
        }
        p.setStatus(PaymentStatus.FUNDED);
        p.setFundedAt(LocalDateTime.now());

        Application app = p.getApplication();
        if (app.getStatus() == ApplicationStatus.COMPLETED) {
            release(p);
        } else {
            notifications.notify(app.getStudent(), NotificationType.PAYMENT, "Your pay is secured",
                    Fmt.inr(p.getAmount()) + " for \"" + app.getShift().getTitle()
                            + "\" is held safely and will be released when you check out.",
                    "/student/earnings", false);
        }
        return Mapper.payment(p);
    }

    private void release(Payment p) {
        p.setStatus(PaymentStatus.RELEASED);
        p.setReleasedAt(LocalDateTime.now());
        Application app = p.getApplication();
        notifications.notify(app.getStudent(), NotificationType.PAYMENT, Fmt.inr(p.getAmount()) + " released",
                "Payment for \"" + app.getShift().getTitle() + "\" has been released to you.",
                "/student/earnings", true);
    }

    private Payment loadForBusiness(Long businessId, Long paymentId) {
        Payment p = payments.findById(paymentId).orElseThrow(() -> ApiException.notFound("Payment not found"));
        if (!p.getApplication().getShift().getBusiness().getId().equals(businessId)) {
            throw ApiException.forbidden("This payment belongs to another business");
        }
        return p;
    }
}
