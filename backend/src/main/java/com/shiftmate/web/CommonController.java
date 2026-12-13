package com.shiftmate.web;

import com.shiftmate.config.AuthUser;
import com.shiftmate.dto.Requests.PushSubscribeRequest;
import com.shiftmate.dto.Requests.PushUnsubscribeRequest;
import com.shiftmate.dto.Requests.RatingRequest;
import com.shiftmate.dto.Responses.CountDto;
import com.shiftmate.dto.Responses.MessageDto;
import com.shiftmate.dto.Responses.NotificationDto;
import com.shiftmate.dto.Responses.PublicKeyDto;
import com.shiftmate.dto.Responses.RatingDto;
import com.shiftmate.service.NotificationService;
import com.shiftmate.service.ProfileService;
import com.shiftmate.service.RatingService;
import com.shiftmate.service.WebPushService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints any logged-in user can use: ratings, notifications and push subscriptions. */
@RestController
public class CommonController {

    private final RatingService ratings;
    private final NotificationService notifications;
    private final ProfileService profiles;
    private final WebPushService push;

    public CommonController(RatingService ratings, NotificationService notifications, ProfileService profiles,
                            WebPushService push) {
        this.ratings = ratings;
        this.notifications = notifications;
        this.profiles = profiles;
        this.push = push;
    }

    // ---------- ratings

    @PostMapping("/api/ratings")
    @ResponseStatus(HttpStatus.CREATED)
    public RatingDto rate(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody RatingRequest req) {
        return ratings.rate(me, req);
    }

    @GetMapping("/api/ratings/received")
    public List<RatingDto> received(@AuthenticationPrincipal AuthUser me) {
        return ratings.received(me.id());
    }

    // ---------- notifications

    @GetMapping("/api/notifications")
    public List<NotificationDto> notifications(@AuthenticationPrincipal AuthUser me) {
        return notifications.latest(me.id());
    }

    @GetMapping("/api/notifications/unread-count")
    public CountDto unread(@AuthenticationPrincipal AuthUser me) {
        return new CountDto(notifications.unseenCount(me.id()));
    }

    @PostMapping("/api/notifications/read-all")
    public MessageDto readAll(@AuthenticationPrincipal AuthUser me) {
        notifications.markAllSeen(me.id());
        return new MessageDto("ok");
    }

    @PostMapping("/api/notifications/{id}/read")
    public MessageDto read(@AuthenticationPrincipal AuthUser me, @PathVariable("id") Long id) {
        notifications.markSeen(me.id(), id);
        return new MessageDto("ok");
    }

    // ---------- push notifications

    @GetMapping("/api/push/public-key")
    public PublicKeyDto publicKey() {
        return new PublicKeyDto(push.publicKey());
    }

    @PostMapping("/api/push/subscribe")
    public MessageDto subscribe(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody PushSubscribeRequest req) {
        profiles.subscribePush(me.id(), req);
        return new MessageDto("Notifications turned on for this device");
    }

    @PostMapping("/api/push/unsubscribe")
    public MessageDto unsubscribe(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody PushUnsubscribeRequest req) {
        profiles.unsubscribePush(me.id(), req.endpoint());
        return new MessageDto("Notifications turned off for this device");
    }

    @PostMapping("/api/push/test")
    public MessageDto test(@AuthenticationPrincipal AuthUser me) {
        profiles.sendTestNotification(me.id());
        return new MessageDto("Test notification sent");
    }
}
