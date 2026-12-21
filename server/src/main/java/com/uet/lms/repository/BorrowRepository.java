package com.uet.lms.repository;

import com.uet.lms.model.Borrow;
import com.uet.lms.model.BorrowStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BorrowRepository extends MongoRepository<Borrow, String> {
    Optional<Borrow> findByUserIdAndBookIdAndStatus(String userId, String bookId, BorrowStatus status);
    Optional<Borrow> findByCopyIdAndStatus(String copyId, BorrowStatus status);
    List<Borrow> findByUserId(String userId);
    List<Borrow> findByUserIdAndStatus(String userId, BorrowStatus status);
    List<Borrow> findByStatus(BorrowStatus status);
    long countByUserIdAndStatus(String userId, BorrowStatus status);
    List<Borrow> findByStatusAndDueDateBefore(BorrowStatus status, Instant instant);
    List<Borrow> findByBookIdAndStatus(String bookId, BorrowStatus status);
    boolean existsByBookIdAndStatus(String bookId, BorrowStatus status);
}
