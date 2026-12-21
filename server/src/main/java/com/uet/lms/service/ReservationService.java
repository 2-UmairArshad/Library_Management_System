package com.uet.lms.service;

import com.uet.lms.dto.CirculationDtos.ReservationResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Book;
import com.uet.lms.model.Copy;
import com.uet.lms.model.CopyStatus;
import com.uet.lms.model.Reservation;
import com.uet.lms.model.ReservationStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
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
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReservationService {
    private static final Set<ReservationStatus> ACTIVE = Set.of(ReservationStatus.PENDING, ReservationStatus.RESERVED);
    private static final Set<ReservationStatus> FINAL = Set.of(
            ReservationStatus.FULFILLED, ReservationStatus.CANCELLED, ReservationStatus.EXPIRED);

    private final ReservationRepository reservationRepository;
    private final CopyRepository copyRepository;
    private final UserRepository userRepository;
    private final BookService bookService;
    private final SubscriptionService subscriptionService;
    private final FineService fineService;
    private final EmailService emailService;
    private final ActivityLogger activityLogger;

    public ReservationResponse create(String bookId, AuthUser actor) {
        if (actor.getRole() != Role.USER) {
            throw new ForbiddenException("Only members can place reservations");
        }
        Book book = bookService.requireBook(bookId);
        subscriptionService.requireActive(actor.getId());
        if (fineService.hasUnpaid(actor.getId())) {
            throw new BadRequestException("Cannot reserve while unpaid fines exist");
        }
        var sub = subscriptionService.requireActive(actor.getId());
        long activeCount = reservationRepository.countByUserIdAndStatusIn(actor.getId(), ACTIVE);
        if (activeCount >= sub.getReservationLimit()) {
            throw new BadRequestException("Reservation quota reached for the current plan");
        }
        if (reservationRepository.findByUserIdAndBookIdAndStatusIn(actor.getId(), book.getId(), ACTIVE).isPresent()) {
            throw new ConflictException("An active reservation already exists for this book");
        }
        long available = copyRepository.countByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE);
        if (available > 0) {
            throw new BadRequestException("Reservations are allowed only when all copies are unavailable");
        }
        User user = userRepository.findById(actor.getId()).orElseThrow(() -> new NotFoundException("User not found"));
        Instant now = Instant.now();
        Reservation reservation = reservationRepository.save(Reservation.builder()
                .userId(user.getId())
                .bookId(book.getId())
                .userSnapshot(SnapshotHelper.user(user))
                .bookSnapshot(SnapshotHelper.book(book))
                .status(ReservationStatus.PENDING)
                .createdAt(now)
                .expiresAt(now.plus(14, ChronoUnit.DAYS))
                .build());
        activityLogger.success(ActivityModule.RESERVATION, "CREATE", actor, List.of(reservation.getId(), book.getId()),
                "Reserved " + book.getTitle());
        return toResponse(reservation);
    }

    public PageResponse<ReservationResponse> list(AuthUser actor, String search, String status, Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<Reservation> source = actor.getRole() == Role.USER
                ? reservationRepository.findByUserId(actor.getId())
                : reservationRepository.findAll();
        List<ReservationResponse> items = source.stream()
                .filter(r -> status == null || status.isBlank() || r.getStatus().name().equalsIgnoreCase(status))
                .filter(r -> matches(r, search))
                .sorted(Comparator.comparing(Reservation::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toResponse)
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public ReservationResponse cancelOwn(String id, AuthUser actor) {
        Reservation reservation = require(id);
        if (!reservation.getUserId().equals(actor.getId())) {
            throw new ForbiddenException("You can cancel only your own reservation");
        }
        return cancel(reservation, actor, "USER_CANCEL");
    }

    public ReservationResponse updateStatus(String id, ReservationStatus status, AuthUser actor) {
        if (status == ReservationStatus.RESERVED) {
            throw new BadRequestException("RESERVED status cannot be set manually");
        }
        Reservation reservation = require(id);
        if (FINAL.contains(reservation.getStatus())) {
            throw new BadRequestException("This reservation is already final");
        }
        if (actor.getRole() == Role.LIBRARIAN_ASSISTANT && status != ReservationStatus.CANCELLED) {
            throw new ForbiddenException("Assistants can only cancel reservations");
        }
        if (status == ReservationStatus.CANCELLED) {
            return cancel(reservation, actor, "STAFF_CANCEL");
        }
        if (status == ReservationStatus.FULFILLED) {
            if (actor.getRole() != Role.LIBRARIAN) {
                throw new ForbiddenException("Only a librarian can mark a reservation fulfilled");
            }
            reservation.setStatus(ReservationStatus.FULFILLED);
            reservationRepository.save(reservation);
            activityLogger.success(ActivityModule.RESERVATION, "FULFILL", actor, List.of(id), "Marked fulfilled");
            return toResponse(reservation);
        }
        throw new BadRequestException("Unsupported reservation status update");
    }

    public void fulfillForIssue(String userId, String bookId) {
        reservationRepository.findByUserIdAndBookIdAndStatus(userId, bookId, ReservationStatus.RESERVED)
                .ifPresent(reservation -> {
                    reservation.setStatus(ReservationStatus.FULFILLED);
                    reservationRepository.save(reservation);
                });
    }

    public void assignNext(String bookId) {
        List<Copy> available = copyRepository.findByBookIdAndStatus(bookId, CopyStatus.AVAILABLE);
        if (available.isEmpty()) {
            return;
        }
        List<Reservation> pending = reservationRepository
                .findByBookIdAndStatusOrderByCreatedAtAsc(bookId, ReservationStatus.PENDING);
        if (pending.isEmpty()) {
            return;
        }
        Reservation next = pending.get(0);
        Copy copy = available.get(0);
        copy.setStatus(CopyStatus.UNAVAILABLE);
        copy.setReservedForUserId(next.getUserId());
        copyRepository.save(copy);
        next.setStatus(ReservationStatus.RESERVED);
        next.setReservedCopyId(copy.getId());
        next.setNotifiedAt(Instant.now());
        reservationRepository.save(next);
        User user = userRepository.findById(next.getUserId()).orElse(null);
        if (user != null) {
            emailService.sendReservationReady(user.getEmail(),
                    next.getBookSnapshot() == null ? "book" : next.getBookSnapshot().getTitle());
        }
        activityLogger.system(ActivityModule.RESERVATION, "ASSIGN",
                List.of(next.getId(), copy.getId()), "Assigned reserved copy",
                com.uet.lms.model.ActivityStatus.SUCCESS);
    }

    public int expireAndReassign() {
        Instant now = Instant.now();
        int changed = 0;
        for (Reservation reservation : reservationRepository.findByStatusAndExpiresAtBefore(ReservationStatus.PENDING, now)) {
            reservation.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(reservation);
            changed++;
        }
        for (Reservation reservation : reservationRepository.findByStatusAndExpiresAtBefore(ReservationStatus.RESERVED, now)) {
            releaseHold(reservation);
            reservation.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(reservation);
            assignNext(reservation.getBookId());
            changed++;
        }
        return changed;
    }

    public long activeCount(String userId) {
        return reservationRepository.countByUserIdAndStatusIn(userId, ACTIVE);
    }

    private ReservationResponse cancel(Reservation reservation, AuthUser actor, String action) {
        if (FINAL.contains(reservation.getStatus())) {
            throw new BadRequestException("This reservation is already final");
        }
        boolean wasReserved = reservation.getStatus() == ReservationStatus.RESERVED;
        String bookId = reservation.getBookId();
        releaseHold(reservation);
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(reservation);
        activityLogger.success(ActivityModule.RESERVATION, action, actor, List.of(reservation.getId()), "Cancelled reservation");
        if (wasReserved) {
            assignNext(bookId);
        }
        return toResponse(reservation);
    }

    private void releaseHold(Reservation reservation) {
        if (reservation.getReservedCopyId() == null) {
            return;
        }
        copyRepository.findById(reservation.getReservedCopyId()).ifPresent(copy -> {
            if (reservation.getUserId().equals(copy.getReservedForUserId())) {
                copy.setReservedForUserId(null);
                if (copy.getStatus() == CopyStatus.UNAVAILABLE) {
                    copy.setStatus(CopyStatus.AVAILABLE);
                }
                copyRepository.save(copy);
            }
        });
        reservation.setReservedCopyId(null);
    }

    private Reservation require(String id) {
        IdValidator.requireObjectId(id, "reservation id");
        return reservationRepository.findById(id).orElseThrow(() -> new NotFoundException("Reservation not found"));
    }

    private boolean matches(Reservation reservation, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String q = search.toLowerCase(Locale.ROOT);
        return (reservation.getUserSnapshot() != null && (
                contains(reservation.getUserSnapshot().getName(), q) || contains(reservation.getUserSnapshot().getEmail(), q)))
                || (reservation.getBookSnapshot() != null && contains(reservation.getBookSnapshot().getTitle(), q));
    }

    private boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }

    public ReservationResponse toResponse(Reservation reservation) {
        return ReservationResponse.builder()
                .id(reservation.getId())
                .userId(reservation.getUserId())
                .bookId(reservation.getBookId())
                .userSnapshot(reservation.getUserSnapshot())
                .bookSnapshot(reservation.getBookSnapshot())
                .status(reservation.getStatus())
                .createdAt(reservation.getCreatedAt())
                .expiresAt(reservation.getExpiresAt())
                .reservedCopyId(reservation.getReservedCopyId())
                .build();
    }
}
