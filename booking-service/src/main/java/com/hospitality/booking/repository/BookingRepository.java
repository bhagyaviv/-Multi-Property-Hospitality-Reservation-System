package com.hospitality.booking.repository;

import com.hospitality.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUserIdOrderByBookingDateDesc(Long userId);

    List<Booking> findByStatusAndPaymentDeadlineBefore(String status, LocalDateTime now);

    List<Booking> findByRoomIdAndStatusAndPaymentDeadlineBefore(Long roomId, String status, LocalDateTime now);

    @Query("SELECT COUNT(b) FROM Booking b " +
           "WHERE b.roomId = :roomId " +
           "AND b.status IN ('CONFIRMED', 'PENDING_PAYMENT') " +
           "AND b.checkInDate < :checkOutDate " +
           "AND b.checkOutDate > :checkInDate")
    long countOverlappingBookings(@Param("roomId") Long roomId,
                                  @Param("checkInDate") LocalDate checkInDate,
                                  @Param("checkOutDate") LocalDate checkOutDate);

    @Query("SELECT b FROM Booking b " +
           "WHERE b.roomId = :roomId " +
           "AND b.status IN ('CONFIRMED', 'PENDING_PAYMENT') " +
           "AND b.checkInDate < :checkOutDate " +
           "AND b.checkOutDate > :checkInDate")
    List<Booking> findOverlappingBookings(@Param("roomId") Long roomId,
                                         @Param("checkInDate") LocalDate checkInDate,
                                         @Param("checkOutDate") LocalDate checkOutDate);
}
