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
@Document(collection = "backup_meta")
public class BackupMeta {
    @Id
    private String id;
    @Indexed
    private String fileName;
    private String createdBy;
    private long sizeBytes;
    private BackupStatus status;
    @Indexed
    private Instant createdAt;
    private Instant restoredAt;
}
