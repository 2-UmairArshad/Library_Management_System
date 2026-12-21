package com.uet.lms.repository;

import com.uet.lms.model.Reservation;
import com.uet.lms.model.ReservationStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends MongoRepository<Reservation, String> {
    List<Reservation> findByUserId(String userId);
    List<Reservation> findByBookIdAndStatusOrderByCreatedAtAsc(String bookId, ReservationStatus status);
    Optional<Reservation> findByUserIdAndBookIdAndStatusIn(String userId, String bookId, Collection<ReservationStatus> statuses);
    long countByUserIdAndStatusIn(String userId, Collection<ReservationStatus> statuses);
    List<Reservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant instant);
    Optional<Reservation> findByUserIdAndBookIdAndStatus(String userId, String bookId, ReservationStatus status);
    List<Reservation> findByStatus(ReservationStatus status);
}
