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
@Document(collection = "borrows")
public class Borrow {
    @Id
    private String id;
    @Indexed
    private String userId;
    @Indexed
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
    private String issuedBy;
    private String returnedBy;
    private Instant dueSoonNotifiedAt;
}
