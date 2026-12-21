package com.uet.lms;

import com.uet.lms.dto.OrderDtos;
import com.uet.lms.dto.UserDtos;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.model.Order;
import com.uet.lms.model.OrderItem;
import com.uet.lms.model.OrderStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.repository.OrderRepository;
import com.uet.lms.repository.SubscriptionRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.service.BookService;
import com.uet.lms.service.BorrowService;
import com.uet.lms.service.OrderService;
import com.uet.lms.service.SequenceService;
import com.uet.lms.service.SubscriptionService;
import com.uet.lms.service.UserService;
import com.uet.lms.util.ActivityLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRulesTest {
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock SubscriptionService subscriptionService;
    @Mock SubscriptionRepository subscriptionRepository;
    @Mock BorrowRepository borrowRepository;
    @Mock BorrowService borrowService;
    @Mock ActivityLogger activityLogger;
    @Mock OrderRepository orderRepository;
    @Mock SequenceService sequenceService;
    @Mock BookService bookService;

    UserService userService;
    OrderService orderService;
    AuthUser admin = new AuthUser("adm", "Admin", "admin@lms.com", Role.ADMIN, true, true);
    AuthUser supplier = new AuthUser("507f1f77bcf86cd799439011", "Sup", "supplier@lms.com", Role.SUPPLIER, true, true);

    @BeforeEach
    void setup() {
        userService = new UserService(userRepository, passwordEncoder, subscriptionService, subscriptionRepository,
                borrowRepository, borrowService, activityLogger);
        orderService = new OrderService(orderRepository, userRepository, sequenceService, bookService, activityLogger);
    }

    @Test
    void adminCannotCreateAdminOrMemberAccounts() {
        UserDtos.CreateUserRequest req = new UserDtos.CreateUserRequest();
        req.setName("X");
        req.setEmail("x@lms.com");
        req.setPassword("Pass@1234");
        req.setRole(Role.ADMIN);
        assertThrows(BadRequestException.class, () -> userService.create(req, admin));
        req.setRole(Role.USER);
        assertThrows(BadRequestException.class, () -> userService.create(req, admin));
    }

    @Test
    void adminAccountsCannotBeDeactivated() {
        User adminUser = User.builder().id("507f1f77bcf86cd799439011").role(Role.ADMIN).email("admin@lms.com").build();
        when(userRepository.findById(adminUser.getId())).thenReturn(Optional.of(adminUser));
        assertThrows(ForbiddenException.class, () -> userService.setActive(adminUser.getId(), false, admin));
    }

    @Test
    void supplierCannotProcessAnotherSuppliersOrder() {
        Order order = Order.builder().id("507f1f77bcf86cd799439012").supplierId("other")
                .status(OrderStatus.PENDING)
                .items(List.of(OrderItem.builder().title("T").author("A").requestedQty(1).build()))
                .build();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        OrderDtos.ProcessOrderRequest req = new OrderDtos.ProcessOrderRequest();
        OrderDtos.ProcessItem item = new OrderDtos.ProcessItem();
        item.setTitle("T");
        item.setAuthor("A");
        item.setAvailableQty(1);
        item.setPricePerUnit(BigDecimal.TEN);
        req.setItems(List.of(item));
        assertThrows(ForbiddenException.class, () -> orderService.process(order.getId(), req, supplier));
    }

    @Test
    void availableQtyCannotExceedRequested() {
        Order order = Order.builder().id("507f1f77bcf86cd799439012").supplierId(supplier.getId())
                .status(OrderStatus.PENDING)
                .items(List.of(OrderItem.builder().title("T").author("A").requestedQty(1).build()))
                .build();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        OrderDtos.ProcessOrderRequest req = new OrderDtos.ProcessOrderRequest();
        OrderDtos.ProcessItem item = new OrderDtos.ProcessItem();
        item.setTitle("T");
        item.setAuthor("A");
        item.setAvailableQty(5);
        item.setPricePerUnit(BigDecimal.TEN);
        req.setItems(List.of(item));
        assertThrows(BadRequestException.class, () -> orderService.process(order.getId(), req, supplier));
    }

    @Test
    void confirmOnlyFromDelivered() {
        Order order = Order.builder().id("507f1f77bcf86cd799439012").supplierId("s")
                .status(OrderStatus.PROCESSED).items(List.of()).build();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        assertThrows(BadRequestException.class, () -> orderService.confirm(order.getId(), admin));
    }
}
