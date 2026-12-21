package com.uet.lms.scheduler;

import com.uet.lms.service.MaintenanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
@org.springframework.core.annotation.Order(2)
@RequiredArgsConstructor
public class MaintenanceScheduler implements ApplicationRunner {
    private final MaintenanceService maintenanceService;
    private final ReentrantLock lock = new ReentrantLock();

    @Override
    public void run(ApplicationArguments args) {
        runSafely();
    }

    @Scheduled(fixedRate = 60000)
    public void tick() {
        runSafely();
    }

    private void runSafely() {
        if (!lock.tryLock()) {
            log.debug("Skipping overlapping maintenance run");
            return;
        }
        try {
            maintenanceService.runAll();
        } catch (Exception ex) {
            log.warn("Maintenance job failed: {}", ex.getMessage());
        } finally {
            lock.unlock();
        }
    }
}
