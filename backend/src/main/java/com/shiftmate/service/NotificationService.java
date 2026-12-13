package com.shiftmate.service;

import com.shiftmate.domain.Notification;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Role;
import com.shiftmate.domain.User;
import com.shiftmate.dto.Responses.NotificationDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.NotificationRepository;
import com.shiftmate.repository.UserRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * One place that tells a user about something. Each notification is:
 *   1. saved in the database (the bell icon / notifications page)
 *   2. pushed live over WebSocket if the app is open
 *   3. sent as a phone push notification if the user enabled them
 *   4. optionally emailed (for important things like bookings and cancellations)
 *
 * Steps 2-4 only happen after the database transaction commits, so users are
 * never told about something that was rolled back.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final SimpMessagingTemplate messaging;
    private final WebPushService push;
    private final EmailService email;

    public NotificationService(NotificationRepository notifications, UserRepository users,
                               SimpMessagingTemplate messaging, WebPushService push, EmailService email) {
        this.notifications = notifications;
        this.users = users;
        this.messaging = messaging;
        this.push = push;
        this.email = email;
    }

    @Transactional
    public void notify(User user, NotificationType type, String title, String message, String link, boolean alsoEmail) {
        Notification saved = notifications.save(new Notification(user, type, Fmt.truncate(title, 150),
                Fmt.truncate(message, 500), link));
        NotificationDto dto = Mapper.notification(saved);
        Long userId = user.getId();
        String address = user.getEmail();
        afterCommit(() -> {
            try {
                messaging.convertAndSendToUser(String.valueOf(userId), "/queue/notifications", dto);
            } catch (Exception e) {
                log.debug("WebSocket send failed: {}", e.getMessage());
            }
            push.sendToUser(userId, dto.title(), dto.message(), link);
            if (alsoEmail) {
                email.send(address, dto.title(), dto.message());
            }
        });
    }

    @Transactional
    public void notifyAdmins(NotificationType type, String title, String message, String link, boolean alsoEmail) {
        for (User admin : users.findByRole(Role.ADMIN)) {
            notify(admin, type, title, message, link, alsoEmail);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> latest(Long userId) {
        return notifications.findLatest(userId, PageRequest.of(0, 50)).stream().map(Mapper::notification).toList();
    }

    @Transactional(readOnly = true)
    public long unseenCount(Long userId) {
        return notifications.countUnseen(userId);
    }

    @Transactional
    public void markAllSeen(Long userId) {
        notifications.markAllSeen(userId);
    }

    @Transactional
    public void markSeen(Long userId, Long notificationId) {
        Notification n = notifications.findById(notificationId)
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (!n.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("Not your notification");
        }
        n.setSeen(true);
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
