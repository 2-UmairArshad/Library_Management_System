package com.uet.lms.service;

import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.ActivityStatus;
import com.uet.lms.model.Borrow;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.util.ActivityLogger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaintenanceService {
    private final ReservationService reservationService;
    private final BorrowService borrowService;
    private final BorrowRepository borrowRepository;
    private final SubscriptionService subscriptionService;
    private final AuthService authService;
    private final EmailService emailService;
    private final ActivityLogger activityLogger;

    public void runAll() {
        int expired = reservationService.expireAndReassign();
        int lost = 0;
        for (Borrow borrow : borrowService.overdueBeyond(30)) {
            borrowService.markLostAndFine(borrow);
            lost++;
        }
        int reminders = 0;
        for (Borrow borrow : borrowService.dueSoon()) {
            if (borrow.getUserSnapshot() != null) {
                emailService.sendDueSoon(borrow.getUserSnapshot().getEmail(),
                        borrow.getBookSnapshot() == null ? "book" : borrow.getBookSnapshot().getTitle(),
                        String.valueOf(borrow.getDueDate()));
            }
            borrow.setDueSoonNotifiedAt(Instant.now());
            borrowRepository.save(borrow);
            reminders++;
        }
        int subs = subscriptionService.expireDue();
        int tokens = authService.cleanupExpiredTokens();
        log.debug("Maintenance: expiredReservations={}, lost={}, reminders={}, subs={}, tokens={}",
                expired, lost, reminders, subs, tokens);
        if (expired + lost + reminders + subs + tokens > 0) {
            activityLogger.system(ActivityModule.BORROW, "MAINTENANCE", List.of(),
                    "expired=" + expired + ", lost=" + lost + ", reminders=" + reminders
                            + ", subscriptions=" + subs + ", tokens=" + tokens,
                    ActivityStatus.SUCCESS);
        }
    }
}
