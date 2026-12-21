package com.uet.lms.service;

import com.uet.lms.dto.OrderDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Order;
import com.uet.lms.model.OrderItem;
import com.uet.lms.model.OrderStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.OrderRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final SequenceService sequenceService;
    private final BookService bookService;
    private final ActivityLogger activityLogger;

    public OrderDtos.OrderResponse create(OrderDtos.CreateOrderRequest request, AuthUser actor) {
        IdValidator.requireObjectId(request.getSupplierId(), "supplier id");
        User supplier = userRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new NotFoundException("Supplier not found"));
        if (supplier.getRole() != Role.SUPPLIER) {
            throw new BadRequestException("Orders can be assigned only to supplier accounts");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BadRequestException("An order requires at least one item");
        }
        List<OrderItem> items = new ArrayList<>();
        for (OrderDtos.CreateItem item : request.getItems()) {
            ValidationHelper.requirePositiveInt(item.getRequestedQty(), "Requested quantity");
            items.add(OrderItem.builder()
                    .title(ValidationHelper.requireText(item.getTitle(), "Title"))
                    .author(ValidationHelper.requireText(item.getAuthor(), "Author"))
                    .requestedQty(item.getRequestedQty())
                    .availableQty(0)
                    .pricePerUnit(BigDecimal.ZERO)
                    .build());
        }
        Instant now = Instant.now();
        Order order = orderRepository.save(Order.builder()
                .orderId(sequenceService.nextOrderId())
                .supplierId(supplier.getId())
                .supplierName(supplier.getName())
                .items(items)
                .status(OrderStatus.PENDING)
                .payableTotal(BigDecimal.ZERO)
                .createdBy(actor.getId())
                .createdAt(now)
                .updatedAt(now)
                .build());
        activityLogger.success(ActivityModule.ORDER, "CREATE", actor, List.of(order.getId()),
                "Created order " + order.getOrderId());
        return toResponse(order);
    }

    public PageResponse<OrderDtos.OrderResponse> list(AuthUser actor, String search, String status,
                                                      Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<Order> source = actor.getRole() == Role.SUPPLIER
                ? orderRepository.findBySupplierId(actor.getId())
                : orderRepository.findAll();
        List<OrderDtos.OrderResponse> items = source.stream()
                .filter(o -> status == null || status.isBlank() || o.getStatus().name().equalsIgnoreCase(status))
                .filter(o -> matches(o, search))
                .sorted(Comparator.comparing(Order::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toResponse)
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public OrderDtos.OrderResponse get(String id, AuthUser actor) {
        return toResponse(requireVisible(id, actor));
    }

    public OrderDtos.OrderResponse process(String id, OrderDtos.ProcessOrderRequest request, AuthUser actor) {
        Order order = requireVisible(id, actor);
        if (actor.getRole() != Role.SUPPLIER || !order.getSupplierId().equals(actor.getId())) {
            throw new ForbiddenException("Only the assigned supplier can process this order");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BadRequestException("Only pending orders can be processed");
        }
        if (request.getItems() == null || request.getItems().size() != order.getItems().size()) {
            throw new BadRequestException("Processed items must match the original order lines");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < order.getItems().size(); i++) {
            OrderItem original = order.getItems().get(i);
            OrderDtos.ProcessItem incoming = request.getItems().get(i);
            if (incoming.getAvailableQty() == null || incoming.getAvailableQty() < 0
                    || incoming.getAvailableQty() > original.getRequestedQty()) {
                throw new BadRequestException("Available quantity must be between 0 and the requested quantity");
            }
            ValidationHelper.requireNonNegative(incoming.getPricePerUnit(), "Price per unit");
            original.setAvailableQty(incoming.getAvailableQty());
            original.setPricePerUnit(incoming.getPricePerUnit());
            total = total.add(incoming.getPricePerUnit().multiply(BigDecimal.valueOf(incoming.getAvailableQty())));
        }
        order.setPayableTotal(total);
        order.setStatus(OrderStatus.PROCESSED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        activityLogger.success(ActivityModule.ORDER, "PROCESS", actor, List.of(order.getId()),
                "Processed order " + order.getOrderId());
        return toResponse(order);
    }

    public OrderDtos.OrderResponse saveDraft(String id, OrderDtos.ProcessOrderRequest request, AuthUser actor) {
        Order order = requireVisible(id, actor);
        if (actor.getRole() != Role.SUPPLIER || !order.getSupplierId().equals(actor.getId())) {
            throw new ForbiddenException("Only the assigned supplier can edit this order");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BadRequestException("Only pending orders can be edited");
        }
        if (request.getItems() == null || request.getItems().size() != order.getItems().size()) {
            throw new BadRequestException("Processed items must match the original order lines");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < order.getItems().size(); i++) {
            OrderItem original = order.getItems().get(i);
            OrderDtos.ProcessItem incoming = request.getItems().get(i);
            if (incoming.getAvailableQty() == null || incoming.getAvailableQty() < 0
                    || incoming.getAvailableQty() > original.getRequestedQty()) {
                throw new BadRequestException("Available quantity must be between 0 and the requested quantity");
            }
            ValidationHelper.requireNonNegative(incoming.getPricePerUnit(), "Price per unit");
            original.setAvailableQty(incoming.getAvailableQty());
            original.setPricePerUnit(incoming.getPricePerUnit());
            total = total.add(incoming.getPricePerUnit().multiply(BigDecimal.valueOf(incoming.getAvailableQty())));
        }
        order.setPayableTotal(total);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        return toResponse(order);
    }

    public OrderDtos.OrderResponse deliver(String id, AuthUser actor) {
        Order order = requireVisible(id, actor);
        if (actor.getRole() != Role.SUPPLIER || !order.getSupplierId().equals(actor.getId())) {
            throw new ForbiddenException("Only the assigned supplier can mark delivery");
        }
        if (order.getStatus() != OrderStatus.PROCESSED) {
            throw new BadRequestException("Only processed orders can be marked delivered");
        }
        order.setStatus(OrderStatus.DELIVERED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        activityLogger.success(ActivityModule.ORDER, "DELIVER", actor, List.of(order.getId()),
                "Marked delivered " + order.getOrderId());
        return toResponse(order);
    }

    public OrderDtos.OrderResponse confirm(String id, AuthUser actor) {
        Order order = requireVisible(id, actor);
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BadRequestException("Only delivered orders can be confirmed");
        }
        for (OrderItem item : order.getItems()) {
            if (item.getAvailableQty() > 0) {
                bookService.upsertFromOrder(item.getTitle(), item.getAuthor(), item.getPricePerUnit(), item.getAvailableQty());
            }
        }
        order.setStatus(OrderStatus.CONFIRMED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        activityLogger.success(ActivityModule.ORDER, "CONFIRM", actor, List.of(order.getId()),
                "Confirmed order " + order.getOrderId() + " and updated inventory");
        return toResponse(order);
    }

    private Order requireVisible(String id, AuthUser actor) {
        Order order;
        if (IdValidator.isObjectId(id)) {
            order = orderRepository.findById(id).orElse(null);
        } else {
            order = orderRepository.findByOrderId(id).orElse(null);
        }
        if (order == null) {
            throw new NotFoundException("Order not found");
        }
        if (actor.getRole() == Role.SUPPLIER && !order.getSupplierId().equals(actor.getId())) {
            throw new ForbiddenException("Access denied");
        }
        return order;
    }

    private boolean matches(Order order, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String q = search.toLowerCase(Locale.ROOT);
        return (order.getOrderId() != null && order.getOrderId().toLowerCase(Locale.ROOT).contains(q))
                || (order.getSupplierName() != null && order.getSupplierName().toLowerCase(Locale.ROOT).contains(q));
    }

    public OrderDtos.OrderResponse toResponse(Order order) {
        return OrderDtos.OrderResponse.builder()
                .id(order.getId())
                .orderId(order.getOrderId())
                .supplierId(order.getSupplierId())
                .supplierName(order.getSupplierName())
                .items(order.getItems())
                .status(order.getStatus())
                .payableTotal(order.getPayableTotal())
                .createdBy(order.getCreatedBy())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }
}
