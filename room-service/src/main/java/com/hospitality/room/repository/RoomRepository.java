package com.hospitality.room.repository;

import com.hospitality.room.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByPropertyId(Long propertyId);
    List<Room> findByAvailabilityStatus(String availabilityStatus);
    boolean existsByPropertyIdAndRoomNumber(Long propertyId, String roomNumber);
}
