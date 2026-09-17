package com.hospitality.property.service;

import com.hospitality.property.dto.PropertyRequest;
import com.hospitality.property.dto.PropertyResponse;
import com.hospitality.property.entity.Property;
import com.hospitality.property.exception.ResourceNotFoundException;
import com.hospitality.property.repository.PropertyRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class PropertyService {

    private final PropertyRepository propertyRepository;

    public PropertyService(PropertyRepository propertyRepository) {
        this.propertyRepository = propertyRepository;
    }

    public List<PropertyResponse> getAllProperties(String search) {
        List<Property> properties;
        if (search != null && !search.trim().isEmpty()) {
            properties = propertyRepository.searchProperties(search.trim());
        } else {
            properties = propertyRepository.findAll();
        }
        return properties.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public PropertyResponse getPropertyById(Long id) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found with id: " + id));
        return mapToResponse(property);
    }

    public PropertyResponse createProperty(PropertyRequest request) {
        Property property = new Property();
        property.setName(request.getName().trim());
        property.setLocation(request.getLocation().trim());
        property.setDescription(request.getDescription());
        property.setContact(request.getContact().trim());

        Property saved = propertyRepository.save(property);
        return mapToResponse(saved);
    }

    public PropertyResponse updateProperty(Long id, PropertyRequest request) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found with id: " + id));

        property.setName(request.getName().trim());
        property.setLocation(request.getLocation().trim());
        property.setDescription(request.getDescription());
        property.setContact(request.getContact().trim());

        Property updated = propertyRepository.save(property);
        return mapToResponse(updated);
    }

    public void deleteProperty(Long id) {
        if (!propertyRepository.existsById(id)) {
            throw new ResourceNotFoundException("Property not found with id: " + id);
        }
        propertyRepository.deleteById(id);
    }

    private PropertyResponse mapToResponse(Property property) {
        return new PropertyResponse(
                property.getPropertyId(),
                property.getName(),
                property.getLocation(),
                property.getDescription(),
                property.getContact()
        );
    }
}
