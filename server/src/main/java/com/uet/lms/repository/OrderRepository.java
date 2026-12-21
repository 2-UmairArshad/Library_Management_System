package com.uet.lms.repository;

import com.uet.lms.model.Order;
import com.uet.lms.model.OrderStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends MongoRepository<Order, String> {
    Optional<Order> findByOrderId(String orderId);
    List<Order> findBySupplierId(String supplierId);
    long countByStatus(OrderStatus status);
}
