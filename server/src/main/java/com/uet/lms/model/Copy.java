package com.uet.lms.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "copies")
public class Copy {
    @Id
    private String id;
    @Indexed
    private String bookId;
    @Indexed(unique = true)
    private String copyCode;
    private CopyStatus status;
    private int conditionLevel;
    private String section;
    private String shelfNo;
    private String reservedForUserId;
}
