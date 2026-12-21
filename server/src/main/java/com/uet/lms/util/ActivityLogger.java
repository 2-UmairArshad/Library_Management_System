package com.uet.lms.util;

import com.uet.lms.model.ActivityLog;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.ActivityStatus;
import com.uet.lms.model.ActorSnapshot;
import com.uet.lms.model.User;
import com.uet.lms.repository.ActivityLogRepository;
import com.uet.lms.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ActivityLogger {
    private final ActivityLogRepository activityLogRepository;

    public void success(ActivityModule module, String action, AuthUser actor, List<String> related, String details) {
        write(module, action, actorSnapshot(actor), related, details, ActivityStatus.SUCCESS);
    }

    public void failed(ActivityModule module, String action, AuthUser actor, List<String> related, String details) {
        write(module, action, actorSnapshot(actor), related, details, ActivityStatus.FAILED);
    }

    public void success(ActivityModule module, String action, User actor, List<String> related, String details) {
        write(module, action, userSnapshot(actor), related, details, ActivityStatus.SUCCESS);
    }

    public void failed(ActivityModule module, String action, User actor, List<String> related, String details) {
        write(module, action, userSnapshot(actor), related, details, ActivityStatus.FAILED);
    }

    public void system(ActivityModule module, String action, List<String> related, String details, ActivityStatus status) {
        write(module, action, ActorSnapshot.builder().id("system").name("System").role("SYSTEM").build(),
                related, details, status);
    }

    private void write(ActivityModule module, String action, ActorSnapshot actor, List<String> related,
                       String details, ActivityStatus status) {
        if (module == null || action == null || action.isBlank() || actor == null || details == null || status == null) {
            throw new IllegalArgumentException("Activity log requires module, action, actor, details and status");
        }
        ActivityLog log = ActivityLog.builder()
                .module(module)
                .action(action)
                .actor(actor)
                .relatedEntities(related == null ? new ArrayList<>() : new ArrayList<>(related))
                .details(details)
                .status(status)
                .createdAt(Instant.now())
                .build();
        activityLogRepository.save(log);
    }

    private ActorSnapshot actorSnapshot(AuthUser actor) {
        if (actor == null) {
            return ActorSnapshot.builder().id("anonymous").name("Anonymous").role("GUEST").build();
        }
        return ActorSnapshot.builder()
                .id(actor.getId())
                .name(actor.getName())
                .role(actor.getRole().name())
                .build();
    }

    private ActorSnapshot userSnapshot(User actor) {
        if (actor == null) {
            return ActorSnapshot.builder().id("anonymous").name("Anonymous").role("GUEST").build();
        }
        return ActorSnapshot.builder()
                .id(actor.getId())
                .name(actor.getName())
                .role(actor.getRole().name())
                .build();
    }
}
