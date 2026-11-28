package com.hospitality.ai.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ExtractedPreferences {
    private String location;
    private BigDecimal minBudget;
    private BigDecimal maxBudget;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Integer guests;
    private Integer roomsNeeded;
    private List<String> amenities = new ArrayList<>();
    private String preferenceType; // luxury, budget, family, romantic, business, resort, suite
    private boolean comparisonRequested;
    private List<String> requestedPropertyNames = new ArrayList<>();
    private String intent; // RECOMMEND, COMPARE, CLARIFY

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public BigDecimal getMinBudget() {
        return minBudget;
    }

    public void setMinBudget(BigDecimal minBudget) {
        this.minBudget = minBudget;
    }

    public BigDecimal getMaxBudget() {
        return maxBudget;
    }

    public void setMaxBudget(BigDecimal maxBudget) {
        this.maxBudget = maxBudget;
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

    public Integer getGuests() {
        return guests;
    }

    public void setGuests(Integer guests) {
        this.guests = guests;
    }

    public Integer getRoomsNeeded() {
        return roomsNeeded;
    }

    public void setRoomsNeeded(Integer roomsNeeded) {
        this.roomsNeeded = roomsNeeded;
    }

    public List<String> getAmenities() {
        return amenities;
    }

    public void setAmenities(List<String> amenities) {
        this.amenities = amenities != null ? amenities : new ArrayList<>();
    }

    public String getPreferenceType() {
        return preferenceType;
    }

    public void setPreferenceType(String preferenceType) {
        this.preferenceType = preferenceType;
    }

    public boolean isComparisonRequested() {
        return comparisonRequested;
    }

    public void setComparisonRequested(boolean comparisonRequested) {
        this.comparisonRequested = comparisonRequested;
    }

    public List<String> getRequestedPropertyNames() {
        return requestedPropertyNames;
    }

    public void setRequestedPropertyNames(List<String> requestedPropertyNames) {
        this.requestedPropertyNames = requestedPropertyNames != null ? requestedPropertyNames : new ArrayList<>();
    }

    public String getIntent() {
        return intent;
    }

    public void setIntent(String intent) {
        this.intent = intent;
    }
}
