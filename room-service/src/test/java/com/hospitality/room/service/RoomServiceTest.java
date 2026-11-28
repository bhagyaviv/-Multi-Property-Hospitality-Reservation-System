package com.hospitality.room.service;

import com.hospitality.room.dto.RoomRequest;
import com.hospitality.room.dto.RoomResponse;
import com.hospitality.room.entity.Room;
import com.hospitality.room.exception.ResourceNotFoundException;
import com.hospitality.room.repository.RoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @InjectMocks
    private RoomService roomService;

    private Room sampleRoom;
    private RoomRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleRoom = new Room(1L, 10L, "101", "Deluxe Suite", 150.0, 2, "AVAILABLE");
        sampleRequest = new RoomRequest(10L, "101", "Deluxe Suite", 150.0, 2, "AVAILABLE");
    }

    @Test
    @DisplayName("getAllRooms returns all mapped room responses")
    void testGetAllRooms() {
        when(roomRepository.findAll()).thenReturn(List.of(sampleRoom));

        List<RoomResponse> result = roomService.getAllRooms();

        assertEquals(1, result.size());
        assertEquals("101", result.get(0).getRoomNumber());
        assertEquals(150.0, result.get(0).getPrice());
        verify(roomRepository, times(1)).findAll();
    }

    @Test
    @DisplayName("getRoomById returns room when ID exists")
    void testGetRoomById_Success() {
        when(roomRepository.findById(1L)).thenReturn(Optional.of(sampleRoom));

        RoomResponse result = roomService.getRoomById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getRoomId());
        assertEquals("101", result.getRoomNumber());
    }

    @Test
    @DisplayName("getRoomById throws ResourceNotFoundException when ID does not exist")
    void testGetRoomById_NotFound() {
        when(roomRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> roomService.getRoomById(999L));
    }

    @Test
    @DisplayName("getRoomsByPropertyId filters rooms by propertyId")
    void testGetRoomsByPropertyId() {
        when(roomRepository.findByPropertyId(10L)).thenReturn(List.of(sampleRoom));

        List<RoomResponse> result = roomService.getRoomsByPropertyId(10L);

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).getPropertyId());
    }

    @Test
    @DisplayName("getAvailableRooms returns only rooms with AVAILABLE status")
    void testGetAvailableRooms() {
        when(roomRepository.findByAvailabilityStatus("AVAILABLE")).thenReturn(List.of(sampleRoom));

        List<RoomResponse> result = roomService.getAvailableRooms();

        assertEquals(1, result.size());
        assertEquals("AVAILABLE", result.get(0).getAvailabilityStatus());
    }

    @Test
    @DisplayName("createRoom successfully saves and returns room")
    void testCreateRoom_Success() {
        when(roomRepository.save(any(Room.class))).thenAnswer(invocation -> {
            Room r = invocation.getArgument(0);
            r.setRoomId(1L);
            return r;
        });

        RoomResponse result = roomService.createRoom(sampleRequest);

        assertNotNull(result);
        assertEquals(1L, result.getRoomId());
        assertEquals("101", result.getRoomNumber());
        assertEquals("AVAILABLE", result.getAvailabilityStatus());
        verify(roomRepository, times(1)).save(any(Room.class));
    }

    @Test
    @DisplayName("createRoom throws IllegalArgumentException on zero or negative price")
    void testCreateRoom_InvalidPrice() {
        sampleRequest.setPrice(0.0);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(sampleRequest));

        sampleRequest.setPrice(-50.0);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(sampleRequest));
    }

    @Test
    @DisplayName("createRoom throws IllegalArgumentException on zero or negative capacity")
    void testCreateRoom_InvalidCapacity() {
        sampleRequest.setCapacity(0);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(sampleRequest));

        sampleRequest.setCapacity(-1);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(sampleRequest));
    }

    @Test
    @DisplayName("updateRoom successfully updates room properties")
    void testUpdateRoom_Success() {
        when(roomRepository.findById(1L)).thenReturn(Optional.of(sampleRoom));
        when(roomRepository.save(any(Room.class))).thenReturn(sampleRoom);

        RoomRequest updateReq = new RoomRequest(10L, "102", "Executive Suite", 250.0, 3, "AVAILABLE");
        RoomResponse result = roomService.updateRoom(1L, updateReq);

        assertNotNull(result);
        verify(roomRepository).save(sampleRoom);
    }

    @Test
    @DisplayName("updateAvailability updates availabilityStatus")
    void testUpdateAvailability_Success() {
        when(roomRepository.findById(1L)).thenReturn(Optional.of(sampleRoom));
        when(roomRepository.save(any(Room.class))).thenReturn(sampleRoom);

        RoomResponse result = roomService.updateAvailability(1L, "BOOKED");

        assertNotNull(result);
        assertEquals("BOOKED", sampleRoom.getAvailabilityStatus());
        verify(roomRepository).save(sampleRoom);
    }

    @Test
    @DisplayName("deleteRoom deletes existing room")
    void testDeleteRoom_Success() {
        when(roomRepository.existsById(1L)).thenReturn(true);
        doNothing().when(roomRepository).deleteById(1L);

        assertDoesNotThrow(() -> roomService.deleteRoom(1L));
        verify(roomRepository).deleteById(1L);
    }

    @Test
    @DisplayName("deleteRoom throws ResourceNotFoundException on non-existent room")
    void testDeleteRoom_NotFound() {
        when(roomRepository.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> roomService.deleteRoom(999L));
        verify(roomRepository, never()).deleteById(anyLong());
    }
}
