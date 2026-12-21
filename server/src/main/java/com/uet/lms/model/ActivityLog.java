package com.uet.lms.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "activity_logs")
public class ActivityLog {
    @Id
    private String id;
    @Indexed
    private ActivityModule module;
    @Indexed
    private String action;
    private ActorSnapshot actor;
    @Builder.Default
    private List<String> relatedEntities = new ArrayList<>();
    private String details;
    @Indexed
    private ActivityStatus status;
    @Indexed
    private Instant createdAt;
}
