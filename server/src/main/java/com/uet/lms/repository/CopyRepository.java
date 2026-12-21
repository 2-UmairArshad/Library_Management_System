package com.uet.lms.repository;

import com.uet.lms.model.Copy;
import com.uet.lms.model.CopyStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface CopyRepository extends MongoRepository<Copy, String> {
    List<Copy> findByBookId(String bookId);
    List<Copy> findByBookIdAndStatus(String bookId, CopyStatus status);
    long countByBookId(String bookId);
    long countByBookIdAndStatus(String bookId, CopyStatus status);
    Optional<Copy> findByCopyCode(String copyCode);
    Optional<Copy> findFirstByBookIdAndReservedForUserId(String bookId, String userId);
    boolean existsByCopyCode(String copyCode);
}
