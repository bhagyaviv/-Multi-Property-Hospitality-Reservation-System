package com.hospitality.ai.dto;

import java.io.Serializable;
import java.math.BigDecimal;

public class RoomDTO implements Serializable {
    private Long roomId;
    private Long propertyId;
    private String roomNumber;
    private String roomType;
    private BigDecimal price;
    private Integer capacity;
    private String availabilityStatus;

    public RoomDTO() {
    }

    public RoomDTO(Long roomId, Long propertyId, String roomNumber, String roomType,
                   BigDecimal price, Integer capacity, String availabilityStatus) {
        this.roomId = roomId;
        this.propertyId = propertyId;
        this.roomNumber = roomNumber;
        this.roomType = roomType;
        this.price = price;
        this.capacity = capacity;
        this.availabilityStatus = availabilityStatus;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public Long getPropertyId() {
        return propertyId;
    }

    public void setPropertyId(Long propertyId) {
        this.propertyId = propertyId;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    public String getRoomType() {
        return roomType;
    }

    public void setRoomType(String roomType) {
        this.roomType = roomType;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public String getAvailabilityStatus() {
        return availabilityStatus;
    }

    public void setAvailabilityStatus(String availabilityStatus) {
        this.availabilityStatus = availabilityStatus;
    }
}
