package com.hospitality.booking.dto;

public class PropertyDTO {
    private Long propertyId;
    private String name;
    private String location;

    public PropertyDTO() {}

    public Long getPropertyId() { return propertyId; }
    public void setPropertyId(Long propertyId) { this.propertyId = propertyId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
}
