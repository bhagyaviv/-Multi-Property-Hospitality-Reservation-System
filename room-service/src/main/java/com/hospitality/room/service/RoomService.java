package com.hospitality.room.service;

import com.hospitality.room.dto.RoomRequest;
import com.hospitality.room.dto.RoomResponse;
import com.hospitality.room.entity.Room;
import com.hospitality.room.exception.ResourceNotFoundException;
import com.hospitality.room.repository.RoomRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RoomService {

    private final RoomRepository roomRepository;

    public RoomService(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    public List<RoomResponse> getAllRooms() {
        return roomRepository.findAll().stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public RoomResponse getRoomById(Long id) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));
        return mapToResponse(room);
    }

    public List<RoomResponse> getRoomsByPropertyId(Long propertyId) {
        return roomRepository.findByPropertyId(propertyId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<RoomResponse> getAvailableRooms() {
        return roomRepository.findByAvailabilityStatus("AVAILABLE").stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public RoomResponse createRoom(RoomRequest request) {
        if (request.getPrice() <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero");
        }
        if (request.getCapacity() <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than zero");
        }

        Room room = new Room();
        room.setPropertyId(request.getPropertyId());
        room.setRoomNumber(request.getRoomNumber().trim());
        room.setRoomType(request.getRoomType().trim());
        room.setPrice(request.getPrice());
        room.setCapacity(request.getCapacity());

        String status = request.getAvailabilityStatus();
        if (status == null || status.isBlank()) {
            status = "AVAILABLE";
        }
        room.setAvailabilityStatus(status.trim().toUpperCase());

        Room saved = roomRepository.save(room);
        return mapToResponse(saved);
    }

    public RoomResponse updateRoom(Long id, RoomRequest request) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));

        if (request.getPrice() <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero");
        }
        if (request.getCapacity() <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than zero");
        }

        room.setPropertyId(request.getPropertyId());
        room.setRoomNumber(request.getRoomNumber().trim());
        room.setRoomType(request.getRoomType().trim());
        room.setPrice(request.getPrice());
        room.setCapacity(request.getCapacity());

        if (request.getAvailabilityStatus() != null && !request.getAvailabilityStatus().isBlank()) {
            room.setAvailabilityStatus(request.getAvailabilityStatus().trim().toUpperCase());
        }

        Room updated = roomRepository.save(room);
        return mapToResponse(updated);
    }

    public RoomResponse updateAvailability(Long id, String status) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));

        room.setAvailabilityStatus(status.trim().toUpperCase());
        Room updated = roomRepository.save(room);
        return mapToResponse(updated);
    }

    public void deleteRoom(Long id) {
        if (!roomRepository.existsById(id)) {
            throw new ResourceNotFoundException("Room not found with id: " + id);
        }
        roomRepository.deleteById(id);
    }

    private RoomResponse mapToResponse(Room room) {
        return new RoomResponse(
                room.getRoomId(),
                room.getPropertyId(),
                room.getRoomNumber(),
                room.getRoomType(),
                room.getPrice(),
                room.getCapacity(),
                room.getAvailabilityStatus()
        );
    }
}
