package com.uet.lms.service;

import com.uet.lms.dto.CirculationDtos.PlanUpdateRequest;
import com.uet.lms.dto.CirculationDtos.SubscriptionResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.PlanType;
import com.uet.lms.model.Subscription;
import com.uet.lms.model.SubscriptionStatus;
import com.uet.lms.model.User;
import com.uet.lms.repository.SubscriptionRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class SubscriptionService {
    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final ActivityLogger activityLogger;

    public Subscription createDefault(String userId) {
        return subscriptionRepository.findByUserId(userId).orElseGet(() -> createDefaultInternal(userId));
    }

    private Subscription createDefaultInternal(String userId) {
        Instant now = Instant.now();
        PlanType plan = PlanType.BASIC;
        Subscription sub = Subscription.builder()
                .userId(userId)
                .plan(plan)
                .status(SubscriptionStatus.ACTIVE)
                .borrowLimit(plan.getBorrowLimit())
                .reservationLimit(plan.getReservationLimit())
                .startDate(now)
                .expiryDate(now.plus(plan.getDurationDays(), ChronoUnit.DAYS))
                .build();
        return subscriptionRepository.save(sub);
    }

    public Subscription requireActive(String userId) {
        Subscription sub = subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("No subscription found"));
        refreshStatus(sub);
        if (sub.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new BadRequestException("Subscription is not active");
        }
        return sub;
    }

    public void refreshStatus(Subscription sub) {
        if (sub.getStatus() == SubscriptionStatus.ACTIVE
                && sub.getExpiryDate() != null
                && sub.getExpiryDate().isBefore(Instant.now())) {
            sub.setStatus(SubscriptionStatus.EXPIRED);
            subscriptionRepository.save(sub);
        }
    }

    public SubscriptionResponse mine(AuthUser actor) {
        Subscription sub = subscriptionRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new NotFoundException("Subscription not found"));
        refreshStatus(sub);
        return toResponse(sub, userRepository.findById(actor.getId()).orElse(null));
    }

    public PageResponse<SubscriptionResponse> list(String search, String plan, String status, Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<SubscriptionResponse> items = subscriptionRepository.findAll().stream()
                .peek(this::refreshStatus)
                .map(sub -> toResponse(sub, userRepository.findById(sub.getUserId()).orElse(null)))
                .filter(r -> search == null || search.isBlank()
                        || (r.getUserEmail() != null && r.getUserEmail().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                        || (r.getUserName() != null && r.getUserName().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))))
                .filter(r -> plan == null || plan.isBlank() || r.getPlan().name().equalsIgnoreCase(plan))
                .filter(r -> status == null || status.isBlank() || r.getStatus().name().equalsIgnoreCase(status))
                .sorted(Comparator.comparing(SubscriptionResponse::getUserEmail, Comparator.nullsLast(String::compareTo)))
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public SubscriptionResponse updatePlan(String userId, PlanUpdateRequest request, AuthUser actor) {
        IdValidator.requireObjectId(userId, "user id");
        User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        Subscription sub = subscriptionRepository.findByUserId(userId)
                .orElseGet(() -> createDefault(userId));
        PlanType plan = request.getPlan();
        Instant now = Instant.now();
        sub.setPlan(plan);
        sub.setBorrowLimit(plan.getBorrowLimit());
        sub.setReservationLimit(plan.getReservationLimit());
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setStartDate(now);
        sub.setExpiryDate(now.plus(plan.getDurationDays(), ChronoUnit.DAYS));
        subscriptionRepository.save(sub);
        activityLogger.success(ActivityModule.SUBSCRIPTION, "UPDATE_PLAN", actor,
                List.of(userId, sub.getId()), "Updated plan for " + user.getEmail() + " to " + plan);
        return toResponse(sub, user);
    }

    public int expireDue() {
        List<Subscription> due = subscriptionRepository.findByStatusAndExpiryDateBefore(
                SubscriptionStatus.ACTIVE, Instant.now());
        due.forEach(sub -> {
            sub.setStatus(SubscriptionStatus.EXPIRED);
            subscriptionRepository.save(sub);
        });
        return due.size();
    }

    public SubscriptionResponse toResponse(Subscription sub, User user) {
        return SubscriptionResponse.builder()
                .id(sub.getId())
                .userId(sub.getUserId())
                .userName(user == null ? null : user.getName())
                .userEmail(user == null ? null : user.getEmail())
                .plan(sub.getPlan())
                .status(sub.getStatus())
                .borrowLimit(sub.getBorrowLimit())
                .reservationLimit(sub.getReservationLimit())
                .startDate(sub.getStartDate())
                .expiryDate(sub.getExpiryDate())
                .build();
    }
}
