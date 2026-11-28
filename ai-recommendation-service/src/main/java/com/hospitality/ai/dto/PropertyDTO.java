package com.hospitality.ai.dto;

import java.io.Serializable;

public class PropertyDTO implements Serializable {
    private Long propertyId;
    private String name;
    private String location;
    private String description;
    private String contact;

    public PropertyDTO() {
    }

    public PropertyDTO(Long propertyId, String name, String location, String description, String contact) {
        this.propertyId = propertyId;
        this.name = name;
        this.location = location;
        this.description = description;
        this.contact = contact;
    }

    public Long getPropertyId() {
        return propertyId;
    }

    public void setPropertyId(Long propertyId) {
        this.propertyId = propertyId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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
}
