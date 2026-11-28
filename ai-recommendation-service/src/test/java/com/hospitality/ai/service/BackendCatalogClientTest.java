package com.hospitality.ai.service;

import com.hospitality.ai.dto.PropertyDTO;
import com.hospitality.ai.dto.RoomDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BackendCatalogClientTest {

    @Test
    void fetchesPropertiesRoomsAndBatchAvailabilityAndHandlesServiceErrors() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.createServer(restTemplate);
        BackendCatalogClient client = new BackendCatalogClient(restTemplate);

        server.expect(requestTo("http://property-service/api/properties"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"propertyId\":1,\"name\":\"Azure Bay\",\"location\":\"Goa\"}]", MediaType.APPLICATION_JSON));

        List<PropertyDTO> props = client.fetchAllProperties();
        assertThat(props).hasSize(1);
        assertThat(props.get(0).getName()).isEqualTo("Azure Bay");

        server.reset();
        server.expect(requestTo("http://room-service/api/rooms"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"roomId\":101,\"propertyId\":1,\"roomNumber\":\"101\",\"roomType\":\"Deluxe\",\"price\":8500,\"capacity\":2,\"availabilityStatus\":\"AVAILABLE\"}]", MediaType.APPLICATION_JSON));

        List<RoomDTO> rooms = client.fetchAllRooms();
        assertThat(rooms).hasSize(1);
        assertThat(rooms.get(0).getRoomId()).isEqualTo(101L);

        server.reset();
        server.expect(requestTo("http://booking-service/api/bookings/availability/batch"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"101\":true}", MediaType.APPLICATION_JSON));

        var avail = client.checkBatchAvailability(List.of(101L), LocalDate.now().plusDays(5), LocalDate.now().plusDays(7));
        assertThat(avail.verified()).isTrue();
        assertThat(avail.roomAvailability().get(101L)).isTrue();

        server.reset();
        server.expect(requestTo("http://booking-service/api/bookings/availability/batch"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        var failedAvail = client.checkBatchAvailability(List.of(101L), LocalDate.now().plusDays(5), LocalDate.now().plusDays(7));
        assertThat(failedAvail.verified()).isFalse();
        assertThat(failedAvail.roomAvailability()).isEmpty();
    }
}
