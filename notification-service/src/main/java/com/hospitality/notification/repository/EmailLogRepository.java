package com.hospitality.notification.repository;

import com.hospitality.notification.entity.EmailLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {
    Optional<EmailLog> findByBookingId(Long bookingId);
    boolean existsByBookingIdAndStatus(Long bookingId, String status);
}
