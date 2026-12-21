package com.uet.lms.service;

import com.uet.lms.dto.CirculationDtos.FineLine;
import com.uet.lms.dto.CirculationDtos.FineResponse;
import com.uet.lms.dto.CirculationDtos.FineSummary;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Book;
import com.uet.lms.model.Borrow;
import com.uet.lms.model.Fine;
import com.uet.lms.model.FineType;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.FineRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.SnapshotHelper;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class FineService {
    private final FineRepository fineRepository;
    private final SequenceService sequenceService;
    private final ActivityLogger activityLogger;

    @Value("${lms.fine.overdue-per-day:20}")
    private BigDecimal overduePerDay;

    @Value("${lms.fine.damage-per-level:100}")
    private BigDecimal damagePerLevel;

    public boolean hasUnpaid(String userId) {
        return fineRepository.existsByUserIdAndPaidFalse(userId);
    }

    public Fine create(Borrow borrow, User user, Book book, FineType type, BigDecimal amount) {
        if (type == null) {
            throw new BadRequestException("Fine type is required");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        Fine fine = Fine.builder()
                .fineId(sequenceService.nextFineId())
                .borrowId(borrow.getId())
                .userId(user.getId())
                .userSnapshot(SnapshotHelper.user(user))
                .bookSnapshot(book == null ? borrow.getBookSnapshot() : SnapshotHelper.book(book))
                .type(type)
                .amount(amount)
                .paid(false)
                .createdAt(Instant.now())
                .build();
        return fineRepository.save(fine);
    }

    public List<Fine> applyReturnFines(Borrow borrow, User user, Book book, Instant returnedAt) {
        List<Fine> created = new ArrayList<>();
        long overdueDays = ChronoUnit.DAYS.between(borrow.getDueDate(), returnedAt);
        if (overdueDays > 0) {
            Fine fine = create(borrow, user, book, FineType.OVERDUE,
                    overduePerDay.multiply(BigDecimal.valueOf(overdueDays)));
            if (fine != null) {
                created.add(fine);
            }
        }
        if (borrow.getReturnCondition() != null) {
            int drop = borrow.getIssueCondition() - borrow.getReturnCondition();
            if (drop > 0) {
                Fine fine = create(borrow, user, book, FineType.DAMAGE,
                        damagePerLevel.multiply(BigDecimal.valueOf(drop)));
                if (fine != null) {
                    created.add(fine);
                }
            }
        }
        return created;
    }

    public Fine createLostFine(Borrow borrow, User user, Book book) {
        BigDecimal price = book == null || book.getPrice() == null ? BigDecimal.ZERO : book.getPrice();
        return create(borrow, user, book, FineType.LOST, price);
    }

    public FineSummary summaryForBorrow(String borrowId) {
        List<Fine> fines = fineRepository.findByBorrowId(borrowId);
        BigDecimal total = fines.stream().map(Fine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return FineSummary.builder()
                .borrowId(borrowId)
                .fines(fines.stream().map(this::toLine).toList())
                .total(total)
                .currency("PKR")
                .build();
    }

    public PageResponse<FineResponse> list(AuthUser actor, String search, String type, String paid,
                                           Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<Fine> source = actor.getRole() == Role.USER
                ? fineRepository.findByUserId(actor.getId())
                : fineRepository.findAll();
        List<FineResponse> items = source.stream()
                .filter(f -> type == null || type.isBlank() || f.getType().name().equalsIgnoreCase(type))
                .filter(f -> matchesPaid(f, paid))
                .filter(f -> matches(f, search))
                .sorted(Comparator.comparing(Fine::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toResponse)
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public FineResponse get(String id, AuthUser actor) {
        IdValidator.requireObjectId(id, "fine id");
        Fine fine = fineRepository.findById(id).orElseThrow(() -> new NotFoundException("Fine not found"));
        if (actor.getRole() == Role.USER && !fine.getUserId().equals(actor.getId())) {
            throw new ForbiddenException("Access denied");
        }
        return toResponse(fine);
    }

    public FineSummary collect(String borrowId, AuthUser actor) {
        IdValidator.requireObjectId(borrowId, "borrow id");
        List<Fine> fines = fineRepository.findByBorrowId(borrowId);
        if (fines.isEmpty()) {
            throw new NotFoundException("No fines found for this borrow");
        }
        boolean anyUnpaid = fines.stream().anyMatch(f -> !f.isPaid());
        if (!anyUnpaid) {
            throw new BadRequestException("Fines for this borrow are already paid");
        }
        Instant now = Instant.now();
        for (Fine fine : fines) {
            if (!fine.isPaid()) {
                fine.setPaid(true);
                fine.setPaidAt(now);
                fine.setCollectedBy(actor.getId());
                fineRepository.save(fine);
            }
        }
        activityLogger.success(ActivityModule.FINE, "COLLECT", actor, List.of(borrowId),
                "Collected unpaid fines for borrow " + borrowId);
        return summaryForBorrow(borrowId);
    }

    public BigDecimal outstandingTotal() {
        return fineRepository.findByPaid(false).stream()
                .map(Fine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal outstandingForUser(String userId) {
        return fineRepository.findByUserIdAndPaid(userId, false).stream()
                .map(Fine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean matchesPaid(Fine fine, String paid) {
        if (paid == null || paid.isBlank()) {
            return true;
        }
        if ("paid".equalsIgnoreCase(paid) || "true".equalsIgnoreCase(paid)) {
            return fine.isPaid();
        }
        if ("outstanding".equalsIgnoreCase(paid) || "unpaid".equalsIgnoreCase(paid) || "false".equalsIgnoreCase(paid)) {
            return !fine.isPaid();
        }
        return true;
    }

    private boolean matches(Fine fine, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String q = search.toLowerCase(Locale.ROOT);
        return (fine.getFineId() != null && fine.getFineId().toLowerCase(Locale.ROOT).contains(q))
                || (fine.getUserSnapshot() != null && fine.getUserSnapshot().getEmail() != null
                && fine.getUserSnapshot().getEmail().toLowerCase(Locale.ROOT).contains(q))
                || (fine.getBookSnapshot() != null && fine.getBookSnapshot().getTitle() != null
                && fine.getBookSnapshot().getTitle().toLowerCase(Locale.ROOT).contains(q));
    }

    private FineLine toLine(Fine fine) {
        return FineLine.builder()
                .id(fine.getId())
                .fineId(fine.getFineId())
                .type(fine.getType())
                .amount(fine.getAmount())
                .paid(fine.isPaid())
                .build();
    }

    public FineResponse toResponse(Fine fine) {
        return FineResponse.builder()
                .id(fine.getId())
                .fineId(fine.getFineId())
                .borrowId(fine.getBorrowId())
                .userId(fine.getUserId())
                .userSnapshot(fine.getUserSnapshot())
                .bookSnapshot(fine.getBookSnapshot())
                .type(fine.getType())
                .amount(fine.getAmount())
                .paid(fine.isPaid())
                .paidAt(fine.getPaidAt())
                .collectedBy(fine.getCollectedBy())
                .createdAt(fine.getCreatedAt())
                .build();
    }
}
