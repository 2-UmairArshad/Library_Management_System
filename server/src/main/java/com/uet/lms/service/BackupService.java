package com.uet.lms.service;

import com.uet.lms.dto.AdminDtos.BackupResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.BackupMeta;
import com.uet.lms.model.BackupStatus;
import com.uet.lms.model.RestoreMode;
import com.uet.lms.repository.BackupMetaRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.ValidationHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BackupService {
    private static final List<String> COLLECTIONS = List.of(
            "users", "books", "copies", "subscriptions", "borrows", "reservations",
            "fines", "orders", "activity_logs", "system_state", "counters");

    private final MongoTemplate mongoTemplate;
    private final BackupMetaRepository backupMetaRepository;
    private final SystemStateService systemStateService;
    private final ActivityLogger activityLogger;
    private final ObjectMapper objectMapper;

    @Value("${lms.backup-dir:backups}")
    private String backupDir;

    public BackupResponse create(AuthUser actor) {
        try {
            Path dir = Path.of(backupDir);
            Files.createDirectories(dir);
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("createdAt", Instant.now().toString());
            Map<String, Object> collections = new LinkedHashMap<>();
            for (String name : COLLECTIONS) {
                List<Map<String, Object>> docs = mongoTemplate.findAll(Document.class, name).stream()
                        .map(doc -> {
                            try {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> parsed = objectMapper.readValue(doc.toJson(), Map.class);
                                return parsed;
                            } catch (Exception ex) {
                                throw new IllegalStateException(ex);
                            }
                        })
                        .toList();
                collections.put(name, docs);
            }
            snapshot.put("collections", collections);
            String fileName = "lms-backup-" + Instant.now().toString().replace(":", "-") + ".json";
            Path file = dir.resolve(fileName);
            byte[] bytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(snapshot);
            Files.write(file, bytes);
            BackupMeta meta = backupMetaRepository.save(BackupMeta.builder()
                    .fileName(fileName)
                    .createdBy(actor.getName())
                    .sizeBytes(bytes.length)
                    .status(BackupStatus.COMPLETED)
                    .createdAt(Instant.now())
                    .build());
            activityLogger.success(ActivityModule.BACKUP, "CREATE", actor, List.of(meta.getId()),
                    "Created backup " + fileName);
            return BackupResponse.from(meta);
        } catch (Exception ex) {
            BackupMeta failed = backupMetaRepository.save(BackupMeta.builder()
                    .fileName("failed-" + Instant.now())
                    .createdBy(actor.getName())
                    .sizeBytes(0)
                    .status(BackupStatus.FAILED)
                    .createdAt(Instant.now())
                    .build());
            activityLogger.failed(ActivityModule.BACKUP, "CREATE", actor, List.of(failed.getId()), ex.getMessage());
            throw new BadRequestException("Backup failed: " + ex.getMessage());
        }
    }

    public PageResponse<BackupResponse> list(String search, String status, String sort, Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        Comparator<BackupMeta> comparator = "createdAtAsc".equalsIgnoreCase(sort)
                ? Comparator.comparing(BackupMeta::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                : Comparator.comparing(BackupMeta::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
        List<BackupResponse> items = backupMetaRepository.findAll().stream()
                .filter(m -> search == null || search.isBlank()
                        || m.getFileName().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                .filter(m -> status == null || status.isBlank() || m.getStatus().name().equalsIgnoreCase(status))
                .sorted(comparator)
                .map(BackupResponse::from)
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public BackupResponse restore(String id, RestoreMode mode, AuthUser actor) {
        if (mode == null) {
            throw new BadRequestException("Restore mode is required");
        }
        IdValidator.requireObjectId(id, "backup id");
        BackupMeta meta = backupMetaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Backup not found"));
        Path file = Path.of(backupDir).resolve(meta.getFileName());
        if (!Files.exists(file)) {
            throw new NotFoundException("Backup file is missing");
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> snapshot = objectMapper.readValue(file.toFile(), Map.class);
            @SuppressWarnings("unchecked")
            Map<String, Object> collections = (Map<String, Object>) snapshot.get("collections");
            if (mode == RestoreMode.REPLACE) {
                for (String name : COLLECTIONS) {
                    mongoTemplate.dropCollection(name);
                }
            }
            for (String name : COLLECTIONS) {
                Object raw = collections.get(name);
                if (!(raw instanceof List<?> list)) {
                    continue;
                }
                for (Object item : list) {
                    Document doc = Document.parse(objectMapper.writeValueAsString(item));
                    normalizeId(doc);
                    if (mode == RestoreMode.MERGE) {
                        Object docId = doc.get("_id");
                        if (docId != null && mongoTemplate.exists(
                                org.springframework.data.mongodb.core.query.Query.query(
                                        org.springframework.data.mongodb.core.query.Criteria.where("_id").is(docId)),
                                name)) {
                            continue;
                        }
                        mongoTemplate.insert(doc, name);
                    } else {
                        mongoTemplate.insert(doc, name);
                    }
                }
            }
            systemStateService.incrementEpoch();
            meta.setStatus(BackupStatus.RESTORED);
            meta.setRestoredAt(Instant.now());
            backupMetaRepository.save(meta);
            activityLogger.success(ActivityModule.BACKUP, "RESTORE", actor, List.of(id),
                    "Restored backup " + meta.getFileName() + " using " + mode);
            return BackupResponse.from(meta);
        } catch (Exception ex) {
            throw new BadRequestException("Restore failed: " + ex.getMessage());
        }
    }

    public void delete(String id, AuthUser actor) {
        IdValidator.requireObjectId(id, "backup id");
        BackupMeta meta = backupMetaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Backup not found"));
        try {
            Files.deleteIfExists(Path.of(backupDir).resolve(meta.getFileName()));
        } catch (Exception ignored) {
        }
        backupMetaRepository.delete(meta);
        activityLogger.success(ActivityModule.BACKUP, "DELETE", actor, List.of(id), "Deleted backup " + meta.getFileName());
    }

    private void normalizeId(Document doc) {
        Object id = doc.get("_id");
        if (id instanceof Map<?, ?> map && map.get("$oid") != null) {
            doc.put("_id", new ObjectId(map.get("$oid").toString()));
        } else if (id instanceof String s && ObjectId.isValid(s)) {
            doc.put("_id", new ObjectId(s));
        }
        convertNestedDates(doc);
    }

    @SuppressWarnings("unchecked")
    private void convertNestedDates(Map<String, Object> doc) {
        for (Map.Entry<String, Object> entry : doc.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> map && map.get("$date") != null) {
                Object date = map.get("$date");
                if (date instanceof String s) {
                    entry.setValue(java.util.Date.from(Instant.parse(s)));
                } else if (date instanceof Number n) {
                    entry.setValue(new java.util.Date(n.longValue()));
                } else if (date instanceof Map<?, ?> nested && nested.get("$numberLong") != null) {
                    entry.setValue(new java.util.Date(Long.parseLong(nested.get("$numberLong").toString())));
                }
            } else if (value instanceof Map<?, ?> map) {
                convertNestedDates((Map<String, Object>) map);
            } else if (value instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> nested) {
                        convertNestedDates((Map<String, Object>) nested);
                    }
                }
            }
        }
    }
}
