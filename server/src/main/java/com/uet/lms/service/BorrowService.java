package com.uet.lms.service;

import com.uet.lms.dto.CirculationDtos.BorrowResponse;
import com.uet.lms.dto.CirculationDtos.FineSummary;
import com.uet.lms.dto.CirculationDtos.IssueRequest;
import com.uet.lms.dto.CirculationDtos.ReturnRequest;
import com.uet.lms.dto.CirculationDtos.UserDashboard;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Book;
import com.uet.lms.model.Borrow;
import com.uet.lms.model.BorrowStatus;
import com.uet.lms.model.Copy;
import com.uet.lms.model.CopyStatus;
import com.uet.lms.model.Reservation;
import com.uet.lms.model.ReservationStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.Subscription;
import com.uet.lms.model.User;
import com.uet.lms.repository.BookRepository;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.repository.CopyRepository;
import com.uet.lms.repository.ReservationRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.SnapshotHelper;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class BorrowService {
    private final BorrowRepository borrowRepository;
    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final CopyRepository copyRepository;
    private final ReservationRepository reservationRepository;
    private final BookService bookService;
    private final SubscriptionService subscriptionService;
    private final FineService fineService;
    private final ReservationService reservationService;
    private final ActivityLogger activityLogger;

    public BorrowResponse issue(IssueRequest request, AuthUser actor) {
        requireStaff(actor);
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Member not found"));
        if (user.getRole() != Role.USER) {
            throw new BadRequestException("Books can be issued only to member accounts");
        }
        Book book = bookService.requireBook(request.getBookId());
        Subscription sub = subscriptionService.requireActive(user.getId());
        if (fineService.hasUnpaid(user.getId())) {
            throw new BadRequestException("Member has unpaid fines");
        }
        if (borrowRepository.findByUserIdAndBookIdAndStatus(user.getId(), book.getId(), BorrowStatus.ACTIVE).isPresent()) {
            throw new ConflictException("Member is already borrowing this book");
        }
        long active = borrowRepository.countByUserIdAndStatus(user.getId(), BorrowStatus.ACTIVE);
        if (active >= sub.getBorrowLimit()) {
            throw new BadRequestException("Borrow limit reached for the current plan");
        }
        Copy copy = pickCopy(user, book);
        copy.setStatus(CopyStatus.UNAVAILABLE);
        copy.setReservedForUserId(null);
        copyRepository.save(copy);
        Instant now = Instant.now();
        Borrow borrow = borrowRepository.save(Borrow.builder()
                .userId(user.getId())
                .bookId(book.getId())
                .copyId(copy.getId())
                .userSnapshot(SnapshotHelper.user(user))
                .bookSnapshot(SnapshotHelper.book(book))
                .issuedAt(now)
                .dueDate(now.plus(14, ChronoUnit.DAYS))
                .status(BorrowStatus.ACTIVE)
                .issueCondition(copy.getConditionLevel())
                .issuedBy(actor.getId())
                .build());
        reservationService.fulfillForIssue(user.getId(), book.getId());
        activityLogger.success(ActivityModule.BORROW, "ISSUE", actor, List.of(borrow.getId(), book.getId(), user.getId()),
                "Issued " + book.getTitle() + " to " + user.getEmail());
        return toResponse(borrow, null);
    }

    public BorrowResponse returnBook(ReturnRequest request, AuthUser actor) {
        requireStaff(actor);
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Member not found"));
        Book book = bookService.requireBook(request.getBookId());
        Borrow borrow = borrowRepository.findByUserIdAndBookIdAndStatus(user.getId(), book.getId(), BorrowStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("No active borrow found for this member and book"));
        boolean lost = Boolean.TRUE.equals(request.getLost());
        Instant now = Instant.now();
        Copy copy = copyRepository.findById(borrow.getCopyId())
                .orElseThrow(() -> new NotFoundException("Copy not found"));
        if (lost) {
            borrow.setStatus(BorrowStatus.LOST);
            borrow.setReturnedAt(now);
            borrow.setReturnedBy(actor.getId());
            borrow.setReturnCondition(request.getReturnCondition());
            borrowRepository.save(borrow);
            copy.setStatus(CopyStatus.LOST);
            copyRepository.save(copy);
            fineService.createLostFine(borrow, user, book);
        } else {
            ValidationHelper.requireCondition(request.getReturnCondition());
            borrow.setReturnCondition(request.getReturnCondition());
            borrow.setReturnedAt(now);
            borrow.setReturnedBy(actor.getId());
            borrow.setStatus(BorrowStatus.RETURNED);
            borrowRepository.save(borrow);
            copy.setConditionLevel(request.getReturnCondition());
            copy.setStatus(CopyStatus.AVAILABLE);
            copy.setReservedForUserId(null);
            copyRepository.save(copy);
            fineService.applyReturnFines(borrow, user, book, now);
            reservationService.assignNext(book.getId());
        }
        FineSummary summary = fineService.summaryForBorrow(borrow.getId());
        activityLogger.success(ActivityModule.BORROW, lost ? "MARK_LOST" : "RETURN", actor,
                List.of(borrow.getId()), "Processed return for " + book.getTitle());
        return toResponse(borrow, summary);
    }

    public void markLostAndFine(Borrow borrow) {
        User user = userRepository.findById(borrow.getUserId()).orElse(null);
        Book book = bookRepository.findById(borrow.getBookId()).orElse(null);
        borrow.setStatus(BorrowStatus.LOST);
        borrow.setReturnedAt(Instant.now());
        borrowRepository.save(borrow);
        copyRepository.findById(borrow.getCopyId()).ifPresent(copy -> {
            copy.setStatus(CopyStatus.LOST);
            copy.setReservedForUserId(null);
            copyRepository.save(copy);
        });
        if (user != null) {
            fineService.createLostFine(borrow, user, book);
        }
    }

    public PageResponse<BorrowResponse> list(AuthUser actor, String search, String tab, Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<Borrow> source = actor.getRole() == Role.USER
                ? borrowRepository.findByUserId(actor.getId())
                : borrowRepository.findAll();
        Instant now = Instant.now();
        List<BorrowResponse> items = source.stream()
                .filter(b -> matchesTab(b, tab, now))
                .filter(b -> matches(b, search))
                .sorted(Comparator.comparing(Borrow::getIssuedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(b -> toResponse(b, null))
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public BorrowResponse get(String id, AuthUser actor) {
        IdValidator.requireObjectId(id, "borrow id");
        Borrow borrow = borrowRepository.findById(id).orElseThrow(() -> new NotFoundException("Borrow not found"));
        if (actor.getRole() == Role.USER && !borrow.getUserId().equals(actor.getId())) {
            throw new ForbiddenException("Access denied");
        }
        return toResponse(borrow, fineService.summaryForBorrow(id));
    }

    public UserDashboard dashboard(AuthUser actor) {
        Instant now = Instant.now();
        List<Borrow> borrows = borrowRepository.findByUserId(actor.getId());
        long current = borrows.stream().filter(b -> b.getStatus() == BorrowStatus.ACTIVE).count();
        long overdue = borrows.stream()
                .filter(b -> b.getStatus() == BorrowStatus.ACTIVE && b.getDueDate() != null && b.getDueDate().isBefore(now))
                .count();
        var sub = subscriptionService.mine(actor);
        return UserDashboard.builder()
                .currentlyBorrowed(current)
                .overdue(overdue)
                .activeReservations(reservationService.activeCount(actor.getId()))
                .outstandingFineTotal(fineService.outstandingForUser(actor.getId()))
                .subscription(sub)
                .currency("PKR")
                .build();
    }

    public List<Borrow> overdueBeyond(int days) {
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        return borrowRepository.findByStatusAndDueDateBefore(BorrowStatus.ACTIVE, cutoff);
    }

    public List<Borrow> dueSoon() {
        Instant now = Instant.now();
        Instant horizon = now.plus(2, ChronoUnit.DAYS);
        return borrowRepository.findByStatus(BorrowStatus.ACTIVE).stream()
                .filter(b -> b.getDueSoonNotifiedAt() == null)
                .filter(b -> b.getDueDate() != null && !b.getDueDate().isBefore(now) && !b.getDueDate().isAfter(horizon))
                .toList();
    }

    private Copy pickCopy(User user, Book book) {
        var reserved = reservationRepository.findByUserIdAndBookIdAndStatus(
                user.getId(), book.getId(), ReservationStatus.RESERVED);
        if (reserved.isPresent() && reserved.get().getReservedCopyId() != null) {
            return copyRepository.findById(reserved.get().getReservedCopyId())
                    .orElseThrow(() -> new NotFoundException("Reserved copy not found"));
        }
        return copyRepository.findFirstByBookIdAndReservedForUserId(book.getId(), user.getId())
                .or(() -> copyRepository.findByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE).stream().findFirst())
                .orElseThrow(() -> new BadRequestException("No available copy for this book"));
    }

    private void requireStaff(AuthUser actor) {
        if (actor.getRole() != Role.LIBRARIAN && actor.getRole() != Role.LIBRARIAN_ASSISTANT) {
            throw new ForbiddenException("Only library staff can issue or return books");
        }
    }

    private boolean matchesTab(Borrow borrow, String tab, Instant now) {
        if (tab == null || tab.isBlank() || "all".equalsIgnoreCase(tab)) {
            return true;
        }
        if ("active".equalsIgnoreCase(tab)) {
            return borrow.getStatus() == BorrowStatus.ACTIVE
                    && (borrow.getDueDate() == null || !borrow.getDueDate().isBefore(now));
        }
        if ("overdue".equalsIgnoreCase(tab)) {
            return borrow.getStatus() == BorrowStatus.ACTIVE
                    && borrow.getDueDate() != null && borrow.getDueDate().isBefore(now);
        }
        if ("returned".equalsIgnoreCase(tab)) {
            return borrow.getStatus() == BorrowStatus.RETURNED || borrow.getStatus() == BorrowStatus.LOST;
        }
        return true;
    }

    private boolean matches(Borrow borrow, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String q = search.toLowerCase(Locale.ROOT);
        return (borrow.getBookSnapshot() != null && (
                contains(borrow.getBookSnapshot().getTitle(), q) || contains(borrow.getBookSnapshot().getAuthor(), q)))
                || (borrow.getUserSnapshot() != null && contains(borrow.getUserSnapshot().getEmail(), q));
    }

    private boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }

    public BorrowResponse toResponse(Borrow borrow, FineSummary summary) {
        boolean overdue = borrow.getStatus() == BorrowStatus.ACTIVE
                && borrow.getDueDate() != null
                && borrow.getDueDate().isBefore(Instant.now());
        return BorrowResponse.builder()
                .id(borrow.getId())
                .userId(borrow.getUserId())
                .bookId(borrow.getBookId())
                .copyId(borrow.getCopyId())
                .userSnapshot(borrow.getUserSnapshot())
                .bookSnapshot(borrow.getBookSnapshot())
                .issuedAt(borrow.getIssuedAt())
                .dueDate(borrow.getDueDate())
                .returnedAt(borrow.getReturnedAt())
                .status(borrow.getStatus())
                .issueCondition(borrow.getIssueCondition())
                .returnCondition(borrow.getReturnCondition())
                .overdue(overdue)
                .fineSummary(summary)
                .build();
    }
}
