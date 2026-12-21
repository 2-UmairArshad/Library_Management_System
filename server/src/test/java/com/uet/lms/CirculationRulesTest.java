package com.uet.lms;

import com.uet.lms.dto.BookDtos;
import com.uet.lms.dto.CirculationDtos;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.model.Book;
import com.uet.lms.model.Borrow;
import com.uet.lms.model.BorrowStatus;
import com.uet.lms.model.Copy;
import com.uet.lms.model.CopyStatus;
import com.uet.lms.model.Fine;
import com.uet.lms.model.PlanType;
import com.uet.lms.model.Reservation;
import com.uet.lms.model.ReservationStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.Subscription;
import com.uet.lms.model.SubscriptionStatus;
import com.uet.lms.model.User;
import com.uet.lms.repository.BookRepository;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.repository.CopyRepository;
import com.uet.lms.repository.FineRepository;
import com.uet.lms.repository.ReservationRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.service.BookService;
import com.uet.lms.service.BorrowService;
import com.uet.lms.service.EmailService;
import com.uet.lms.service.FineService;
import com.uet.lms.service.ReservationService;
import com.uet.lms.service.SequenceService;
import com.uet.lms.service.SubscriptionService;
import com.uet.lms.util.ActivityLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CirculationRulesTest {
    @Mock BookRepository bookRepository;
    @Mock CopyRepository copyRepository;
    @Mock BorrowRepository borrowRepository;
    @Mock SequenceService sequenceService;
    @Mock ActivityLogger activityLogger;
    @Mock UserRepository userRepository;
    @Mock ReservationRepository reservationRepository;
    @Mock FineRepository fineRepository;
    @Mock EmailService emailService;
    @Mock SubscriptionService subscriptionService;
    @Mock FineService fineService;
    @Mock ReservationService reservationService;

    BookService bookService;
    FineService realFineService;
    BorrowService borrowService;
    ReservationService realReservationService;
    BookService bookServiceForBorrow;

    AuthUser librarian = new AuthUser("lib", "Lib", "librarian@lms.com", Role.LIBRARIAN, true, true);
    AuthUser assistant = new AuthUser("asst", "Asst", "assistant@lms.com", Role.LIBRARIAN_ASSISTANT, true, true);
    AuthUser member = new AuthUser("user1", "Ali", "user1@lms.com", Role.USER, true, true);

    @BeforeEach
    void setup() {
        bookService = new BookService(bookRepository, copyRepository, borrowRepository, sequenceService, activityLogger);
        realFineService = new FineService(fineRepository, sequenceService, activityLogger);
        ReflectionTestUtils.setField(realFineService, "overduePerDay", new BigDecimal("20"));
        ReflectionTestUtils.setField(realFineService, "damagePerLevel", new BigDecimal("100"));
        bookServiceForBorrow = bookService;
        borrowService = new BorrowService(borrowRepository, userRepository, bookRepository, copyRepository,
                reservationRepository, bookServiceForBorrow, subscriptionService, fineService, reservationService, activityLogger);
        realReservationService = new ReservationService(reservationRepository, copyRepository, userRepository,
                bookService, subscriptionService, fineService, emailService, activityLogger);
    }

    @Test
    void duplicateTitleAuthorIsBlocked() {
        BookDtos.CreateBookRequest req = new BookDtos.CreateBookRequest();
        req.setTitle("1984");
        req.setAuthor("George Orwell");
        req.setPrice(BigDecimal.TEN);
        req.setCopyCount(1);
        when(bookRepository.existsByTitleKeyAndAuthorKey("1984", "george orwell")).thenReturn(true);
        assertThrows(ConflictException.class, () -> bookService.create(req, librarian));
    }

    @Test
    void assistantCannotEditBookMetadata() {
        BookDtos.UpdateBookRequest req = new BookDtos.UpdateBookRequest();
        req.setTitle("New");
        req.setAuthor("Author");
        req.setPrice(BigDecimal.ONE);
        assertThrows(ForbiddenException.class, () -> bookService.update("507f1f77bcf86cd799439011", req, assistant));
    }

    @Test
    void cannotDeleteUnavailableCopy() {
        Copy copy = Copy.builder().id("507f1f77bcf86cd799439011").status(CopyStatus.UNAVAILABLE).bookId("b").build();
        when(copyRepository.findById(copy.getId())).thenReturn(Optional.of(copy));
        assertThrows(ConflictException.class, () -> bookService.deleteCopy(copy.getId(), librarian));
    }

    @Test
    void locationUpdateRequiresSectionAndShelf() {
        Copy copy = Copy.builder().id("507f1f77bcf86cd799439011").status(CopyStatus.AVAILABLE).build();
        when(copyRepository.findById(copy.getId())).thenReturn(Optional.of(copy));
        BookDtos.UpdateCopyRequest req = new BookDtos.UpdateCopyRequest();
        req.setSection("Fiction");
        assertThrows(BadRequestException.class, () -> bookService.updateCopy(copy.getId(), req, librarian));
    }

    @Test
    void cannotDeleteBookWithActiveBorrows() {
        Book book = Book.builder().id("507f1f77bcf86cd799439011").title("1984").build();
        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(borrowRepository.existsByBookIdAndStatus(book.getId(), BorrowStatus.ACTIVE)).thenReturn(true);
        assertThrows(ConflictException.class, () -> bookService.deleteBook(book.getId(), librarian));
    }

    @Test
    void overdueFineUsesDailyRate() {
        when(sequenceService.nextFineId()).thenReturn("FIN-000001");
        when(fineRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Borrow borrow = Borrow.builder().id("br1").issueCondition(4).returnCondition(4)
                .dueDate(Instant.now().minus(2, ChronoUnit.DAYS)).build();
        User user = User.builder().id("u1").name("Ali").email("a@b.c").build();
        Book book = Book.builder().title("T").author("A").isbn("1").price(BigDecimal.TEN).build();
        var fines = realFineService.applyReturnFines(borrow, user, book, Instant.now());
        assertEquals(1, fines.size());
        assertEquals(0, new BigDecimal("40").compareTo(fines.get(0).getAmount()));
    }

    @Test
    void damageFineUsesConditionDrop() {
        when(sequenceService.nextFineId()).thenReturn("FIN-000002");
        when(fineRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Borrow borrow = Borrow.builder().id("br1").issueCondition(4).returnCondition(2)
                .dueDate(Instant.now().plus(2, ChronoUnit.DAYS)).build();
        User user = User.builder().id("u1").name("Ali").email("a@b.c").build();
        var fines = realFineService.applyReturnFines(borrow, user, null, Instant.now());
        assertEquals(0, new BigDecimal("200").compareTo(fines.get(0).getAmount()));
    }

    @Test
    void payingAlreadyPaidFinesIsBlocked() {
        Fine paid = Fine.builder().borrowId("507f1f77bcf86cd799439011").paid(true).amount(BigDecimal.TEN).build();
        when(fineRepository.findByBorrowId("507f1f77bcf86cd799439011")).thenReturn(List.of(paid));
        assertThrows(BadRequestException.class, () -> realFineService.collect("507f1f77bcf86cd799439011", librarian));
    }

    @Test
    void reservationRequiresAllCopiesUnavailable() {
        Book book = Book.builder().id("507f1f77bcf86cd799439011").title("T").author("A").isbn("1").build();
        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(subscriptionService.requireActive(member.getId())).thenReturn(activeSub());
        when(fineService.hasUnpaid(member.getId())).thenReturn(false);
        when(reservationRepository.countByUserIdAndStatusIn(anyString(), any())).thenReturn(0L);
        when(reservationRepository.findByUserIdAndBookIdAndStatusIn(anyString(), anyString(), any())).thenReturn(Optional.empty());
        when(copyRepository.countByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE)).thenReturn(1L);
        assertThrows(BadRequestException.class, () -> realReservationService.create(book.getId(), member));
    }

    @Test
    void reservedStatusCannotBeSetManually() {
        assertThrows(BadRequestException.class,
                () -> realReservationService.updateStatus("507f1f77bcf86cd799439011", ReservationStatus.RESERVED, librarian));
    }

    @Test
    void assistantCannotFulfillReservation() {
        Reservation reservation = Reservation.builder().id("507f1f77bcf86cd799439011")
                .status(ReservationStatus.PENDING).bookId("b").userId("u").build();
        when(reservationRepository.findById(reservation.getId())).thenReturn(Optional.of(reservation));
        assertThrows(ForbiddenException.class,
                () -> realReservationService.updateStatus(reservation.getId(), ReservationStatus.FULFILLED, assistant));
    }

    @Test
    void issueBlockedWhenUnpaidFinesExist() {
        User user = User.builder().id("u1").role(Role.USER).email("user1@lms.com").name("Ali").build();
        Book book = Book.builder().id("507f1f77bcf86cd799439011").title("T").author("A").isbn("1").build();
        when(userRepository.findByEmailIgnoreCase("user1@lms.com")).thenReturn(Optional.of(user));
        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(subscriptionService.requireActive("u1")).thenReturn(activeSub());
        when(fineService.hasUnpaid("u1")).thenReturn(true);
        CirculationDtos.IssueRequest req = new CirculationDtos.IssueRequest();
        req.setEmail("user1@lms.com");
        req.setBookId(book.getId());
        assertThrows(BadRequestException.class, () -> borrowService.issue(req, librarian));
    }

    @Test
    void issueBlockedWhenAlreadyBorrowingSameBook() {
        User user = User.builder().id("u1").role(Role.USER).email("user1@lms.com").name("Ali").build();
        Book book = Book.builder().id("507f1f77bcf86cd799439011").title("T").author("A").isbn("1").build();
        when(userRepository.findByEmailIgnoreCase("user1@lms.com")).thenReturn(Optional.of(user));
        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(subscriptionService.requireActive("u1")).thenReturn(activeSub());
        when(fineService.hasUnpaid("u1")).thenReturn(false);
        when(borrowRepository.findByUserIdAndBookIdAndStatus("u1", book.getId(), BorrowStatus.ACTIVE))
                .thenReturn(Optional.of(Borrow.builder().id("br").build()));
        CirculationDtos.IssueRequest req = new CirculationDtos.IssueRequest();
        req.setEmail("user1@lms.com");
        req.setBookId(book.getId());
        assertThrows(ConflictException.class, () -> borrowService.issue(req, librarian));
    }

    @Test
    void issueBlockedWhenBorrowLimitReached() {
        User user = User.builder().id("u1").role(Role.USER).email("user1@lms.com").name("Ali").build();
        Book book = Book.builder().id("507f1f77bcf86cd799439011").title("T").author("A").isbn("1").build();
        when(userRepository.findByEmailIgnoreCase("user1@lms.com")).thenReturn(Optional.of(user));
        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(subscriptionService.requireActive("u1")).thenReturn(activeSub());
        when(fineService.hasUnpaid("u1")).thenReturn(false);
        when(borrowRepository.findByUserIdAndBookIdAndStatus("u1", book.getId(), BorrowStatus.ACTIVE)).thenReturn(Optional.empty());
        when(borrowRepository.countByUserIdAndStatus("u1", BorrowStatus.ACTIVE)).thenReturn(3L);
        CirculationDtos.IssueRequest req = new CirculationDtos.IssueRequest();
        req.setEmail("user1@lms.com");
        req.setBookId(book.getId());
        assertThrows(BadRequestException.class, () -> borrowService.issue(req, librarian));
    }

    private Subscription activeSub() {
        return Subscription.builder().plan(PlanType.BASIC).status(SubscriptionStatus.ACTIVE)
                .borrowLimit(3).reservationLimit(2).build();
    }
}
