package com.uet.lms;

import com.uet.lms.dto.AdminDtos;
import com.uet.lms.dto.BookDtos;
import com.uet.lms.dto.CirculationDtos;
import com.uet.lms.dto.OrderDtos;
import com.uet.lms.model.CopyStatus;
import com.uet.lms.model.OrderStatus;
import com.uet.lms.model.PlanType;
import com.uet.lms.model.ReservationStatus;
import com.uet.lms.model.RestoreMode;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.CopyRepository;
import com.uet.lms.repository.FineRepository;
import com.uet.lms.repository.ReservationRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.service.BackupService;
import com.uet.lms.service.BookService;
import com.uet.lms.service.BorrowService;
import com.uet.lms.service.OrderService;
import com.uet.lms.service.ReservationService;
import com.uet.lms.service.SubscriptionService;
import com.uet.lms.service.SystemStateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class LmsIntegrationTest {
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired SubscriptionService subscriptionService;
    @Autowired BookService bookService;
    @Autowired BorrowService borrowService;
    @Autowired ReservationService reservationService;
    @Autowired FineRepository fineRepository;
    @Autowired CopyRepository copyRepository;
    @Autowired ReservationRepository reservationRepository;
    @Autowired OrderService orderService;
    @Autowired BackupService backupService;
    @Autowired SystemStateService systemStateService;

    @Test
    void borrowReturnFineAndReservationFifo() {
        User member = saveUser("Member A", "member-a@lms.com", Role.USER);
        User waiter = saveUser("Member B", "member-b@lms.com", Role.USER);
        User staff = saveUser("Lib", "lib-it@lms.com", Role.LIBRARIAN);
        subscriptionService.createDefault(member.getId());
        subscriptionService.createDefault(waiter.getId());
        AuthUser librarian = actor(staff);

        BookDtos.CreateBookRequest create = new BookDtos.CreateBookRequest();
        create.setTitle("FIFO Book");
        create.setAuthor("Queue Author");
        create.setPrice(new BigDecimal("500"));
        create.setCopyCount(1);
        create.setConditionLevel(4);
        BookDtos.BookResponse book = bookService.create(create, librarian);

        CirculationDtos.IssueRequest issue = new CirculationDtos.IssueRequest();
        issue.setEmail(member.getEmail());
        issue.setBookId(book.getId());
        CirculationDtos.BorrowResponse borrowed = borrowService.issue(issue, librarian);
        assertEquals(CopyStatus.UNAVAILABLE, copyRepository.findByBookId(book.getId()).get(0).getStatus());

        reservationService.create(book.getId(), actor(waiter));

        CirculationDtos.ReturnRequest ret = new CirculationDtos.ReturnRequest();
        ret.setEmail(member.getEmail());
        ret.setBookId(book.getId());
        ret.setReturnCondition(2);
        CirculationDtos.BorrowResponse returned = borrowService.returnBook(ret, librarian);
        assertFalse(returned.getFineSummary().getFines().isEmpty());
        assertTrue(fineRepository.findByBorrowId(borrowed.getId()).stream().anyMatch(f -> !f.isPaid()));

        var reserved = reservationRepository.findByUserId(waiter.getId()).get(0);
        assertEquals(ReservationStatus.RESERVED, reserved.getStatus());
        assertEquals(CopyStatus.UNAVAILABLE, copyRepository.findById(reserved.getReservedCopyId()).orElseThrow().getStatus());
    }

    @Test
    void confirmingDeliveredOrderCreatesInventory() {
        User admin = saveUser("Admin IT", "admin-it@lms.com", Role.ADMIN);
        User supplier = saveUser("Supplier IT", "supplier-it@lms.com", Role.SUPPLIER);
        OrderDtos.CreateOrderRequest create = new OrderDtos.CreateOrderRequest();
        create.setSupplierId(supplier.getId());
        OrderDtos.CreateItem item = new OrderDtos.CreateItem();
        item.setTitle("Order Book");
        item.setAuthor("Supply Author");
        item.setRequestedQty(2);
        create.setItems(List.of(item));
        OrderDtos.OrderResponse order = orderService.create(create, actor(admin));

        OrderDtos.ProcessOrderRequest process = new OrderDtos.ProcessOrderRequest();
        OrderDtos.ProcessItem line = new OrderDtos.ProcessItem();
        line.setTitle("Order Book");
        line.setAuthor("Supply Author");
        line.setAvailableQty(2);
        line.setPricePerUnit(new BigDecimal("300"));
        process.setItems(List.of(line));
        orderService.process(order.getId(), process, actor(supplier));
        orderService.deliver(order.getId(), actor(supplier));
        OrderDtos.OrderResponse confirmed = orderService.confirm(order.getId(), actor(admin));
        assertEquals(OrderStatus.CONFIRMED, confirmed.getStatus());
        assertTrue(bookService.list("Order Book", null, 0, 10).getTotal() >= 1);
    }

    @Test
    void restoreIncrementsAuthEpoch() {
        User admin = saveUser("Admin Backup", "admin-bk@lms.com", Role.ADMIN);
        long before = systemStateService.currentEpoch();
        AdminDtos.BackupResponse backup = backupService.create(actor(admin));
        backupService.restore(backup.getId(), RestoreMode.MERGE, actor(admin));
        assertEquals(before + 1, systemStateService.currentEpoch());
    }

    private User saveUser(String name, String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = userRepository.save(User.builder()
                    .name(name)
                    .email(email)
                    .passwordHash(passwordEncoder.encode("Pass@1234"))
                    .role(role)
                    .verified(true)
                    .active(true)
                    .createdAt(Instant.now())
                    .build());
            return user;
        });
    }

    private AuthUser actor(User user) {
        return new AuthUser(user.getId(), user.getName(), user.getEmail(), user.getRole(), true, true);
    }
}
