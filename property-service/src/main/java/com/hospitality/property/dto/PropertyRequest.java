package com.hospitality.property.dto;

import jakarta.validation.constraints.NotBlank;

public class PropertyRequest {

    @NotBlank(message = "Property name is required")
    private String name;

    @NotBlank(message = "Location is required")
    private String location;

    private String description;

    @NotBlank(message = "Contact information is required")
    private String contact;

    public PropertyRequest() {}

    public PropertyRequest(String name, String location, String description, String contact) {
        this.name = name;
        this.location = location;
        this.description = description;
        this.contact = contact;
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
