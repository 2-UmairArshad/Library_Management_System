package com.uet.lms.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "subscriptions")
public class Subscription {
    @Id
    private String id;
    @Indexed(unique = true)
    private String userId;
    private PlanType plan;
    private SubscriptionStatus status;
    private int borrowLimit;
    private int reservationLimit;
    private Instant startDate;
    private Instant expiryDate;
}
