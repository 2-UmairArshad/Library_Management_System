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
@Document(collection = "reservations")
public class Reservation {
    @Id
    private String id;
    @Indexed
    private String userId;
    @Indexed
    private String bookId;
    private UserSnapshot userSnapshot;
    private BookSnapshot bookSnapshot;
    private ReservationStatus status;
    private Instant createdAt;
    private Instant expiresAt;
    private String reservedCopyId;
    private Instant notifiedAt;
}
