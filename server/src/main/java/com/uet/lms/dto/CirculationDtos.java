package com.uet.lms.dto;

import com.uet.lms.model.BookSnapshot;
import com.uet.lms.model.BorrowStatus;
import com.uet.lms.model.FineType;
import com.uet.lms.model.PlanType;
import com.uet.lms.model.ReservationStatus;
import com.uet.lms.model.SubscriptionStatus;
import com.uet.lms.model.UserSnapshot;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class CirculationDtos {
    @Data
    public static class IssueRequest {
        @NotBlank
        @Email
        private String email;
        @NotBlank
        private String bookId;
    }

    @Data
    public static class ReturnRequest {
        @NotBlank
        @Email
        private String email;
        @NotBlank
        private String bookId;
        @NotNull
        private Integer returnCondition;
        private Boolean lost;
    }

    @Data
    public static class ReserveRequest {
        @NotBlank
        private String bookId;
    }

    @Data
    public static class ReservationStatusRequest {
        @NotNull
        private ReservationStatus status;
    }

    @Data
    public static class PlanUpdateRequest {
        @NotNull
        private PlanType plan;
    }

    @Data
    @Builder
    public static class FineLine {
        private String id;
        private String fineId;
        private FineType type;
        private BigDecimal amount;
        private boolean paid;
    }

    @Data
    @Builder
    public static class FineSummary {
        private String borrowId;
        private List<FineLine> fines;
        private BigDecimal total;
        private String currency;
    }

    @Data
    @Builder
    public static class BorrowResponse {
        private String id;
        private String userId;
        private String bookId;
        private String copyId;
        private UserSnapshot userSnapshot;
        private BookSnapshot bookSnapshot;
        private Instant issuedAt;
        private Instant dueDate;
        private Instant returnedAt;
        private BorrowStatus status;
        private int issueCondition;
        private Integer returnCondition;
        private boolean overdue;
        private FineSummary fineSummary;
    }

    @Data
    @Builder
    public static class ReservationResponse {
        private String id;
        private String userId;
        private String bookId;
        private UserSnapshot userSnapshot;
        private BookSnapshot bookSnapshot;
        private ReservationStatus status;
        private Instant createdAt;
        private Instant expiresAt;
        private String reservedCopyId;
    }

    @Data
    @Builder
    public static class FineResponse {
        private String id;
        private String fineId;
        private String borrowId;
        private String userId;
        private UserSnapshot userSnapshot;
        private BookSnapshot bookSnapshot;
        private FineType type;
        private BigDecimal amount;
        private boolean paid;
        private Instant paidAt;
        private String collectedBy;
        private Instant createdAt;
    }

    @Data
    @Builder
    public static class SubscriptionResponse {
        private String id;
        private String userId;
        private String userName;
        private String userEmail;
        private PlanType plan;
        private SubscriptionStatus status;
        private int borrowLimit;
        private int reservationLimit;
        private Instant startDate;
        private Instant expiryDate;
    }

    @Data
    @Builder
    public static class UserDashboard {
        private long currentlyBorrowed;
        private long overdue;
        private long activeReservations;
        private BigDecimal outstandingFineTotal;
        private SubscriptionResponse subscription;
        private String currency;
    }
}
