package com.uet.lms.service;

import com.uet.lms.dto.AdminDtos.AdminDashboard;
import com.uet.lms.model.OrderStatus;
import com.uet.lms.model.Role;
import com.uet.lms.repository.OrderRepository;
import com.uet.lms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final FineService fineService;
    private final ActivityLogService activityLogService;

    public AdminDashboard admin() {
        return AdminDashboard.builder()
                .users(userRepository.count())
                .pendingOrders(orderRepository.countByStatus(OrderStatus.PENDING))
                .outstandingFineAmount(fineService.outstandingTotal())
                .librarians(userRepository.countByRole(Role.LIBRARIAN))
                .assistants(userRepository.countByRole(Role.LIBRARIAN_ASSISTANT))
                .suppliers(userRepository.countByRole(Role.SUPPLIER))
                .members(userRepository.countByRole(Role.USER))
                .recentActivities(activityLogService.recent(8))
                .currency("PKR")
                .build();
    }
}
