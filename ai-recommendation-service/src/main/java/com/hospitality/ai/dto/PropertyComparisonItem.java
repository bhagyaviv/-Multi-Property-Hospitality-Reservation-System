package com.hospitality.ai.dto;

import java.math.BigDecimal;
import java.util.List;

public class PropertyComparisonItem {
    private Long propertyId;
    private String propertyName;
    private String location;
    private String description;
    private String contact;
    private BigDecimal minPricePerNight;
    private BigDecimal maxPricePerNight;
    private int availableRoomCount;
    private int maxRoomCapacity;
    private List<String> roomTypes;
    private List<String> detectedAmenities;
    private List<String> pros;
    private List<String> cons;
    private Long bestMatchingRoomId;

    public Long getPropertyId() {
        return propertyId;
    }

    public void setPropertyId(Long propertyId) {
        this.propertyId = propertyId;
    }

    public String getPropertyName() {
        return propertyName;
    }

    public void setPropertyName(String propertyName) {
        this.propertyName = propertyName;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    public BigDecimal getMinPricePerNight() {
        return minPricePerNight;
    }

    public void setMinPricePerNight(BigDecimal minPricePerNight) {
        this.minPricePerNight = minPricePerNight;
    }

    public BigDecimal getMaxPricePerNight() {
        return maxPricePerNight;
    }

    public void setMaxPricePerNight(BigDecimal maxPricePerNight) {
        this.maxPricePerNight = maxPricePerNight;
    }

    public int getAvailableRoomCount() {
        return availableRoomCount;
    }

    public void setAvailableRoomCount(int availableRoomCount) {
        this.availableRoomCount = availableRoomCount;
    }

    public int getMaxRoomCapacity() {
        return maxRoomCapacity;
    }

    public void setMaxRoomCapacity(int maxRoomCapacity) {
        this.maxRoomCapacity = maxRoomCapacity;
    }

    public List<String> getRoomTypes() {
        return roomTypes;
    }

    public void setRoomTypes(List<String> roomTypes) {
        this.roomTypes = roomTypes;
    }

    public List<String> getDetectedAmenities() {
        return detectedAmenities;
    }

    public void setDetectedAmenities(List<String> detectedAmenities) {
        this.detectedAmenities = detectedAmenities;
    }

    public List<String> getPros() {
        return pros;
    }

    public void setPros(List<String> pros) {
        this.pros = pros;
    }

    public List<String> getCons() {
        return cons;
    }

    public void setCons(List<String> cons) {
        this.cons = cons;
    }

    public Long getBestMatchingRoomId() {
        return bestMatchingRoomId;
    }

    public void setBestMatchingRoomId(Long bestMatchingRoomId) {
        this.bestMatchingRoomId = bestMatchingRoomId;
    }
}
