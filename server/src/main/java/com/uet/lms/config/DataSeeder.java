package com.uet.lms.config;

import com.uet.lms.model.ActivityLog;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.ActivityStatus;
import com.uet.lms.model.ActorSnapshot;
import com.uet.lms.model.Book;
import com.uet.lms.model.Borrow;
import com.uet.lms.model.BorrowStatus;
import com.uet.lms.model.Copy;
import com.uet.lms.model.CopyStatus;
import com.uet.lms.model.Fine;
import com.uet.lms.model.FineType;
import com.uet.lms.model.Order;
import com.uet.lms.model.OrderItem;
import com.uet.lms.model.OrderStatus;
import com.uet.lms.model.Reservation;
import com.uet.lms.model.ReservationStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.ActivityLogRepository;
import com.uet.lms.repository.BookRepository;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.repository.CopyRepository;
import com.uet.lms.repository.FineRepository;
import com.uet.lms.repository.OrderRepository;
import com.uet.lms.repository.ReservationRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.service.SequenceService;
import com.uet.lms.service.SubscriptionService;
import com.uet.lms.service.SystemStateService;
import com.uet.lms.util.SnapshotHelper;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@Profile("!test")
@org.springframework.core.annotation.Order(1)
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {
    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final CopyRepository copyRepository;
    private final BorrowRepository borrowRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final OrderRepository orderRepository;
    private final ActivityLogRepository activityLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final SubscriptionService subscriptionService;
    private final SequenceService sequenceService;
    private final SystemStateService systemStateService;

    @Override
    public void run(ApplicationArguments args) {
        systemStateService.currentEpoch();
        if (userRepository.existsByEmailIgnoreCase("admin@lms.com")) {
            log.info("Seed data already present");
            return;
        }
        User admin = saveUser("Library Admin", "admin@lms.com", "Admin@1234", Role.ADMIN);
        User librarian = saveUser("Ayesha Librarian", "librarian@lms.com", "Pass@1234", Role.LIBRARIAN);
        saveUser("Hamza Assistant", "assistant@lms.com", "Pass@1234", Role.LIBRARIAN_ASSISTANT);
        User supplier = saveUser("Noor Supplies", "supplier@lms.com", "Pass@1234", Role.SUPPLIER);
        User user1 = saveUser("Ali Member", "user1@lms.com", "Pass@1234", Role.USER);
        User user2 = saveUser("Sara Member", "user2@lms.com", "Pass@1234", Role.USER);
        subscriptionService.createDefault(user1.getId());
        subscriptionService.createDefault(user2.getId());

        String[][] catalog = {
                {"The Alchemist", "Paulo Coelho", "850"},
                {"1984", "George Orwell", "720"},
                {"To Kill a Mockingbird", "Harper Lee", "690"},
                {"Pride and Prejudice", "Jane Austen", "640"},
                {"The Great Gatsby", "F. Scott Fitzgerald", "610"},
                {"Sapiens", "Yuval Noah Harari", "1450"},
                {"Atomic Habits", "James Clear", "1200"},
                {"A Brief History of Time", "Stephen Hawking", "980"},
                {"The Hobbit", "J.R.R. Tolkien", "890"},
                {"Harry Potter and the Philosopher's Stone", "J.K. Rowling", "1100"},
                {"The Kite Runner", "Khaled Hosseini", "760"},
                {"Norwegian Wood", "Haruki Murakami", "830"},
                {"Crime and Punishment", "Fyodor Dostoevsky", "910"},
                {"The Odyssey", "Homer", "700"},
                {"Meditations", "Marcus Aurelius", "560"},
                {"Thinking, Fast and Slow", "Daniel Kahneman", "1320"},
                {"Clean Code", "Robert C. Martin", "2100"},
                {"Introduction to Algorithms", "Thomas H. Cormen", "4500"},
                {"The Pragmatic Programmer", "Andrew Hunt", "2400"},
                {"Deep Work", "Cal Newport", "990"},
                {"Educated", "Tara Westover", "870"},
                {"Becoming", "Michelle Obama", "1150"},
                {"The Silk Roads", "Peter Frankopan", "1280"},
                {"Guns, Germs, and Steel", "Jared Diamond", "1040"},
                {"A Game of Thrones", "George R.R. Martin", "1500"}
        };
        String[] sections = {"Fiction", "Science", "History", "Computing", "Biography"};
        List<Book> books = new ArrayList<>();
        int i = 0;
        for (String[] row : catalog) {
            i++;
            Book book = bookRepository.save(Book.builder()
                    .title(row[0])
                    .author(row[1])
                    .titleKey(ValidationHelper.normalizeKey(row[0]))
                    .authorKey(ValidationHelper.normalizeKey(row[1]))
                    .isbn(String.format("978000000%04d", i))
                    .price(new BigDecimal(row[2]))
                    .createdAt(Instant.now().minus(i, ChronoUnit.DAYS))
                    .build());
            books.add(book);
            int copies = 1 + (i % 5);
            for (int c = 1; c <= copies; c++) {
                copyRepository.save(Copy.builder()
                        .bookId(book.getId())
                        .copyCode(sequenceService.nextCopyCode(book.getIsbn()))
                        .status(CopyStatus.AVAILABLE)
                        .conditionLevel(4 - (c % 2))
                        .section(sections[i % sections.length])
                        .shelfNo("S" + ((i % 6) + 1))
                        .build());
            }
        }

        issueSeed(user1, books.get(0), librarian, Instant.now().minus(3, ChronoUnit.DAYS), false);
        issueSeed(user2, books.get(1), librarian, Instant.now().minus(16, ChronoUnit.DAYS), true);
        Borrow overdueBorrow = borrowRepository.findByUserIdAndBookIdAndStatus(user2.getId(), books.get(1).getId(), BorrowStatus.ACTIVE)
                .orElse(null);

        Book reservedBook = books.get(2);
        copyRepository.findByBookId(reservedBook.getId()).forEach(copy -> {
            copy.setStatus(CopyStatus.UNAVAILABLE);
            copyRepository.save(copy);
        });
        Copy held = copyRepository.findByBookId(reservedBook.getId()).get(0);
        held.setReservedForUserId(user1.getId());
        copyRepository.save(held);
        reservationRepository.save(Reservation.builder()
                .userId(user1.getId())
                .bookId(reservedBook.getId())
                .userSnapshot(SnapshotHelper.user(user1))
                .bookSnapshot(SnapshotHelper.book(reservedBook))
                .status(ReservationStatus.RESERVED)
                .createdAt(Instant.now().minus(1, ChronoUnit.DAYS))
                .expiresAt(Instant.now().plus(13, ChronoUnit.DAYS))
                .reservedCopyId(held.getId())
                .notifiedAt(Instant.now())
                .build());

        if (overdueBorrow != null) {
            fineRepository.save(Fine.builder()
                    .fineId(sequenceService.nextFineId())
                    .borrowId(overdueBorrow.getId())
                    .userId(user2.getId())
                    .userSnapshot(SnapshotHelper.user(user2))
                    .bookSnapshot(overdueBorrow.getBookSnapshot())
                    .type(FineType.OVERDUE)
                    .amount(new BigDecimal("40"))
                    .paid(false)
                    .createdAt(Instant.now())
                    .build());
        }

        saveOrder(supplier, admin, OrderStatus.PENDING, "Pending Atlas", "Admin Seed");
        saveOrder(supplier, admin, OrderStatus.PROCESSED, "Processed Atlas", "Admin Seed");
        saveOrder(supplier, admin, OrderStatus.DELIVERED, "Delivered Atlas", "Admin Seed");
        saveOrder(supplier, admin, OrderStatus.CONFIRMED, "Confirmed Atlas", "Admin Seed");

        activityLogRepository.save(ActivityLog.builder()
                .module(ActivityModule.AUTH).action("SEED").actor(ActorSnapshot.builder()
                        .id(admin.getId()).name(admin.getName()).role("ADMIN").build())
                .relatedEntities(List.of(admin.getId()))
                .details("Seeded default accounts and catalog")
                .status(ActivityStatus.SUCCESS)
                .createdAt(Instant.now())
                .build());
        activityLogRepository.save(ActivityLog.builder()
                .module(ActivityModule.BOOK).action("SEED").actor(ActorSnapshot.builder()
                        .id(librarian.getId()).name(librarian.getName()).role("LIBRARIAN").build())
                .relatedEntities(List.of(books.get(0).getId()))
                .details("Seeded catalog inventory")
                .status(ActivityStatus.SUCCESS)
                .createdAt(Instant.now())
                .build());
        log.info("Seed data created");
    }

    private User saveUser(String name, String email, String password, Role role) {
        return userRepository.save(User.builder()
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(role)
                .verified(true)
                .active(true)
                .createdAt(Instant.now())
                .build());
    }

    private void issueSeed(User user, Book book, User staff, Instant issuedAt, boolean overdue) {
        Copy copy = copyRepository.findByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE).get(0);
        copy.setStatus(CopyStatus.UNAVAILABLE);
        copyRepository.save(copy);
        Instant due = overdue ? Instant.now().minus(2, ChronoUnit.DAYS) : issuedAt.plus(14, ChronoUnit.DAYS);
        borrowRepository.save(Borrow.builder()
                .userId(user.getId())
                .bookId(book.getId())
                .copyId(copy.getId())
                .userSnapshot(SnapshotHelper.user(user))
                .bookSnapshot(SnapshotHelper.book(book))
                .issuedAt(issuedAt)
                .dueDate(due)
                .status(BorrowStatus.ACTIVE)
                .issueCondition(copy.getConditionLevel())
                .issuedBy(staff.getId())
                .build());
    }

    private void saveOrder(User supplier, User admin, OrderStatus status, String title, String author) {
        int available = status == OrderStatus.PENDING ? 0 : 2;
        BigDecimal price = status == OrderStatus.PENDING ? BigDecimal.ZERO : new BigDecimal("500");
        Instant now = Instant.now();
        orderRepository.save(Order.builder()
                .orderId(sequenceService.nextOrderId())
                .supplierId(supplier.getId())
                .supplierName(supplier.getName())
                .items(List.of(OrderItem.builder()
                        .title(title)
                        .author(author)
                        .requestedQty(3)
                        .availableQty(available)
                        .pricePerUnit(price)
                        .build()))
                .status(status)
                .payableTotal(price.multiply(BigDecimal.valueOf(available)))
                .createdBy(admin.getId())
                .createdAt(now)
                .updatedAt(now)
                .build());
    }
}
