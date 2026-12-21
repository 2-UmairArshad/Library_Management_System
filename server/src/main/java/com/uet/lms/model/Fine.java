package com.uet.lms.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "fines")
public class Fine {
    @Id
    private String id;
    @Indexed(unique = true)
    private String fineId;
    @Indexed
    private String borrowId;
    @Indexed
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
