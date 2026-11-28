package com.hospitality.ai.dto;

import java.time.LocalDate;
import java.util.List;

public class AvailabilityBatchRequest {
    private List<Long> roomIds;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;

    public AvailabilityBatchRequest() {
    }

    public AvailabilityBatchRequest(List<Long> roomIds, LocalDate checkInDate, LocalDate checkOutDate) {
        this.roomIds = roomIds;
        this.checkInDate = checkInDate;
        this.checkOutDate = checkOutDate;
    }

    public List<Long> getRoomIds() {
        return roomIds;
    }

    public void setRoomIds(List<Long> roomIds) {
        this.roomIds = roomIds;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(LocalDate checkInDate) {
        this.checkInDate = checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public void setCheckOutDate(LocalDate checkOutDate) {
        this.checkOutDate = checkOutDate;
    }
}
