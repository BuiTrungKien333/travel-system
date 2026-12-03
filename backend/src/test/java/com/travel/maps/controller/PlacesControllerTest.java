package com.travel.maps.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.travel.maps.dto.RouteRequest;
import com.travel.maps.dto.RouteResponse;
import com.travel.maps.service.GeoapifyMapsService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class PlacesControllerTest {

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/routes"})
    void routeAliasesReturnTheSameRouteResponse(String path) throws Exception {
        var service = mock(GeoapifyMapsService.class);
        when(service.route(any(RouteRequest.class))).thenReturn(new RouteResponse(1200, 300, "encoded", "geoapify"));
        var mvc = MockMvcBuilders.standaloneSetup(new PlacesController(service)).build();

        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("""
            {
              "origin": {"latitude": 10.7769, "longitude": 106.7009},
              "destination": {"latitude": 10.7829, "longitude": 106.6959},
              "travelMode": "DRIVE"
            }
            """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.distanceMeters").value(1200))
            .andExpect(jsonPath("$.data.durationSeconds").value(300))
            .andExpect(jsonPath("$.data.encodedPolyline").value("encoded"))
            .andExpect(jsonPath("$.data.provider").value("geoapify"));
    }
}
