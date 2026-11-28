package com.hospitality.property.service;

import com.hospitality.property.dto.PropertyRequest;
import com.hospitality.property.dto.PropertyResponse;
import com.hospitality.property.entity.Property;
import com.hospitality.property.exception.ResourceNotFoundException;
import com.hospitality.property.repository.PropertyRepository;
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
class PropertyServiceTest {

    @Mock
    private PropertyRepository propertyRepository;

    @InjectMocks
    private PropertyService propertyService;

    private Property sampleProperty;

    @BeforeEach
    void setUp() {
        sampleProperty = new Property();
        sampleProperty.setPropertyId(1L);
        sampleProperty.setName("Grand Royal Palace");
        sampleProperty.setLocation("Miami Beach, FL");
        sampleProperty.setDescription("Luxury oceanfront resort with full amenities");
        sampleProperty.setContact("+1-305-555-0100");
    }

    @Test
    @DisplayName("Should successfully create a new property")
    void testCreateProperty_Success() {
        PropertyRequest request = new PropertyRequest();
        request.setName("Grand Royal Palace");
        request.setLocation("Miami Beach, FL");
        request.setDescription("Luxury oceanfront resort with full amenities");
        request.setContact("+1-305-555-0100");

        when(propertyRepository.save(any(Property.class))).thenReturn(sampleProperty);

        PropertyResponse response = propertyService.createProperty(request);

        assertNotNull(response);
        assertEquals(1L, response.getPropertyId());
        assertEquals("Grand Royal Palace", response.getName());
        assertEquals("Miami Beach, FL", response.getLocation());
        verify(propertyRepository, times(1)).save(any(Property.class));
    }

    @Test
    @DisplayName("Should return all properties when search query is null or blank")
    void testGetAllProperties_NoSearch() {
        when(propertyRepository.findAll()).thenReturn(List.of(sampleProperty));

        List<PropertyResponse> list = propertyService.getAllProperties(null);
        assertEquals(1, list.size());
        assertEquals("Grand Royal Palace", list.get(0).getName());
    }

    @Test
    @DisplayName("Should filter properties by keyword when search parameter is provided")
    void testGetAllProperties_WithSearch() {
        when(propertyRepository.searchProperties("Miami"))
                .thenReturn(List.of(sampleProperty));

        List<PropertyResponse> list = propertyService.getAllProperties("Miami");
        assertEquals(1, list.size());
        assertEquals("Miami Beach, FL", list.get(0).getLocation());
    }

    @Test
    @DisplayName("Should retrieve property by ID")
    void testGetPropertyById_Success() {
        when(propertyRepository.findById(1L)).thenReturn(Optional.of(sampleProperty));

        PropertyResponse response = propertyService.getPropertyById(1L);
        assertNotNull(response);
        assertEquals(1L, response.getPropertyId());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when property not found")
    void testGetPropertyById_NotFound_ThrowsException() {
        when(propertyRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> propertyService.getPropertyById(99L));
    }

    @Test
    @DisplayName("Should update existing property details")
    void testUpdateProperty_Success() {
        PropertyRequest updateReq = new PropertyRequest();
        updateReq.setName("Grand Royal Palace Updated");
        updateReq.setLocation("Miami Beach, FL");
        updateReq.setDescription("Renovated luxury resort");
        updateReq.setContact("+1-305-555-0199");

        when(propertyRepository.findById(1L)).thenReturn(Optional.of(sampleProperty));
        when(propertyRepository.save(any(Property.class))).thenAnswer(i -> i.getArgument(0));

        PropertyResponse updated = propertyService.updateProperty(1L, updateReq);
        assertEquals("Grand Royal Palace Updated", updated.getName());
        assertEquals("+1-305-555-0199", updated.getContact());
    }

    @Test
    @DisplayName("Should delete property by ID")
    void testDeleteProperty_Success() {
        when(propertyRepository.existsById(1L)).thenReturn(true);
        doNothing().when(propertyRepository).deleteById(1L);

        assertDoesNotThrow(() -> propertyService.deleteProperty(1L));
        verify(propertyRepository, times(1)).deleteById(1L);
    }
}
