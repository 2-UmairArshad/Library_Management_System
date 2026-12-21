package com.uet.lms.repository;

import com.uet.lms.model.Subscription;
import com.uet.lms.model.SubscriptionStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends MongoRepository<Subscription, String> {
    Optional<Subscription> findByUserId(String userId);
    List<Subscription> findByStatusAndExpiryDateBefore(SubscriptionStatus status, Instant instant);
}
