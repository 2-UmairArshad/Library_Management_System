package com.uet.lms.repository;

import com.uet.lms.model.Fine;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface FineRepository extends MongoRepository<Fine, String> {
    List<Fine> findByUserId(String userId);
    List<Fine> findByBorrowId(String borrowId);
    List<Fine> findByUserIdAndPaid(String userId, boolean paid);
    List<Fine> findByBorrowIdAndPaid(String borrowId, boolean paid);
    boolean existsByUserIdAndPaidFalse(String userId);
    List<Fine> findByPaid(boolean paid);
}
