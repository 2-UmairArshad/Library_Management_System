package com.uet.lms.dto;

import com.uet.lms.model.ActivityLog;
import com.uet.lms.model.BackupMeta;
import com.uet.lms.model.RestoreMode;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

public class AdminDtos {
    @Data
    @Builder
    public static class AdminDashboard {
        private long users;
        private long pendingOrders;
        private BigDecimal outstandingFineAmount;
        private long librarians;
        private long assistants;
        private long suppliers;
        private long members;
        private List<ActivityLog> recentActivities;
        private String currency;
    }

    @Data
    public static class RestoreRequest {
        @NotNull
        private RestoreMode mode;
    }

    @Data
    @Builder
    public static class BackupResponse {
        private String id;
        private String fileName;
        private String createdBy;
        private long sizeBytes;
        private String status;
        private java.time.Instant createdAt;
        private java.time.Instant restoredAt;

        public static BackupResponse from(BackupMeta meta) {
            return BackupResponse.builder()
                    .id(meta.getId())
                    .fileName(meta.getFileName())
                    .createdBy(meta.getCreatedBy())
                    .sizeBytes(meta.getSizeBytes())
                    .status(meta.getStatus().name())
                    .createdAt(meta.getCreatedAt())
                    .restoredAt(meta.getRestoredAt())
                    .build();
        }
    }
}
