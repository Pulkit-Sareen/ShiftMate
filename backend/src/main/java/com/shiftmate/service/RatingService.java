package com.shiftmate.service;

import com.shiftmate.config.AuthUser;
import com.shiftmate.domain.Application;
import com.shiftmate.domain.ApplicationStatus;
import com.shiftmate.domain.Business;
import com.shiftmate.domain.NotificationType;
import com.shiftmate.domain.Rating;
import com.shiftmate.domain.Role;
import com.shiftmate.domain.Student;
import com.shiftmate.domain.User;
import com.shiftmate.dto.Requests.RatingRequest;
import com.shiftmate.dto.Responses.RatingDto;
import com.shiftmate.exception.ApiException;
import com.shiftmate.repository.ApplicationRepository;
import com.shiftmate.repository.RatingRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Two-way ratings after a completed shift. A student's rating feeds into their reliability score. */
@Service
public class RatingService {

    private final RatingRepository ratings;
    private final ApplicationRepository applications;
    private final NotificationService notifications;

    public RatingService(RatingRepository ratings, ApplicationRepository applications,
                         NotificationService notifications) {
        this.ratings = ratings;
        this.applications = applications;
        this.notifications = notifications;
    }

    @Transactional
    public RatingDto rate(AuthUser me, RatingRequest req) {
        Application app = applications.findById(req.applicationId())
                .orElseThrow(() -> ApiException.notFound("Shift booking not found"));
        if (app.getStatus() != ApplicationStatus.COMPLETED) {
            throw ApiException.badRequest("You can rate only after the shift is completed");
        }
        Student student = app.getStudent();
        Business business = app.getShift().getBusiness();
        User from;
        User to;
        if (me.role() == Role.STUDENT && student.getId().equals(me.id())) {
            from = student;
            to = business;
        } else if (me.role() == Role.BUSINESS && business.getId().equals(me.id())) {
            from = business;
            to = student;
        } else {
            throw ApiException.forbidden("You weren't part of this shift");
        }
        if (ratings.alreadyRated(app.getId(), from.getId())) {
            throw ApiException.conflict("You have already rated this shift");
        }
        String comment = req.comment() == null || req.comment().isBlank() ? null : req.comment().trim();
        Rating rating = ratings.save(new Rating(app, from, to, req.stars(), comment));

        if (to instanceof Student s) {
            s.addRating(req.stars());
            s.recomputeReliability();
        } else if (to instanceof Business b) {
            b.addRating(req.stars());
        }
        String link = to instanceof Student ? "/student/profile" : "/business/profile";
        notifications.notify(to, NotificationType.RATING, "You got a " + req.stars() + "-star rating",
                from.displayName() + " rated you " + req.stars() + "/5 for \"" + app.getShift().getTitle() + "\""
                        + (comment != null ? ": \"" + Fmt.truncate(comment, 120) + "\"" : "."),
                link, false);
        return Mapper.rating(rating);
    }

    @Transactional(readOnly = true)
    public List<RatingDto> received(Long userId) {
        return ratings.findReceived(userId).stream().map(Mapper::rating).toList();
    }
}
