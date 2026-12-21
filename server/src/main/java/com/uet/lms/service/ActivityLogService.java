package com.uet.lms.service;

import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.model.ActivityLog;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Role;
import com.uet.lms.repository.ActivityLogRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ActivityLogService {
    private final ActivityLogRepository activityLogRepository;

    public PageResponse<ActivityLog> list(AuthUser actor, String module, String action, String status,
                                          String from, String to, String q, Integer limit, Integer page, Integer size) {
        int max = limit == null ? 100 : limit;
        if (max < 1 || max > 1000) {
            throw new BadRequestException("Query limit must be between 1 and 1000");
        }
        int p = page == null || page < 0 ? 0 : page;
        int s = size == null || size < 1 ? Math.min(max, 20) : Math.min(size, max);
        Set<ActivityModule> allowed = allowedModules(actor);
        Instant fromTs = parseInstant(from);
        Instant toTs = parseInstant(to);
        List<ActivityLog> items = activityLogRepository.findAll().stream()
                .filter(log -> allowed.contains(log.getModule()))
                .filter(log -> module == null || module.isBlank() || log.getModule().name().equalsIgnoreCase(module))
                .filter(log -> action == null || action.isBlank() || (log.getAction() != null && log.getAction().equalsIgnoreCase(action)))
                .filter(log -> status == null || status.isBlank() || log.getStatus().name().equalsIgnoreCase(status))
                .filter(log -> fromTs == null || (log.getCreatedAt() != null && !log.getCreatedAt().isBefore(fromTs)))
                .filter(log -> toTs == null || (log.getCreatedAt() != null && !log.getCreatedAt().isAfter(toTs)))
                .filter(log -> matches(log, q))
                .sorted(Comparator.comparing(ActivityLog::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(max)
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public ActivityLog get(String id, AuthUser actor) {
        IdValidator.requireObjectId(id, "activity log id");
        ActivityLog log = activityLogRepository.findById(id)
                .orElseThrow(() -> new com.uet.lms.exception.NotFoundException("Activity log not found"));
        if (!allowedModules(actor).contains(log.getModule())) {
            throw new ForbiddenException("Access denied");
        }
        return log;
    }

    public List<ActivityLog> recent(int n) {
        return activityLogRepository.findAll().stream()
                .sorted(Comparator.comparing(ActivityLog::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(n)
                .toList();
    }

    private Set<ActivityModule> allowedModules(AuthUser actor) {
        if (actor.getRole() == Role.ADMIN) {
            return EnumSet.allOf(ActivityModule.class);
        }
        if (actor.getRole() == Role.LIBRARIAN) {
            return EnumSet.of(ActivityModule.BOOK, ActivityModule.SUBSCRIPTION);
        }
        if (actor.getRole() == Role.LIBRARIAN_ASSISTANT) {
            return EnumSet.of(ActivityModule.BOOK);
        }
        throw new ForbiddenException("Access denied");
    }

    private boolean matches(ActivityLog log, String q) {
        if (q == null || q.isBlank()) {
            return true;
        }
        String needle = q.toLowerCase(Locale.ROOT);
        return (log.getAction() != null && log.getAction().toLowerCase(Locale.ROOT).contains(needle))
                || (log.getDetails() != null && log.getDetails().toLowerCase(Locale.ROOT).contains(needle))
                || (log.getActor() != null && log.getActor().getName() != null
                && log.getActor().getName().toLowerCase(Locale.ROOT).contains(needle));
    }

    private Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (Exception ex) {
            try {
                return Instant.parse(value + "T00:00:00Z");
            } catch (Exception ignored) {
                throw new BadRequestException("Invalid date filter");
            }
        }
    }
}
