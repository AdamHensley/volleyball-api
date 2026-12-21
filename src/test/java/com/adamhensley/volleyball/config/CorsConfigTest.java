package com.adamhensley.volleyball.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

class CorsConfigTest {

    private static final String CLIENT = "https://client.example";
    private static final String OTHER = "https://other.example";

    @Nested
    @SpringBootTest(properties = "app.cors.allowed-origins=" + CLIENT)
    @AutoConfigureMockMvc
    class WithClientOrigin {

        @Autowired
        private MockMvc mockMvc;

        @Test
        void allowsTheClient() throws Exception {
            mockMvc.perform(get("/api/v1/status").header(HttpHeaders.ORIGIN, CLIENT))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, CLIENT));
        }

        @Test
        void allowsPreflightForWrites() throws Exception {
            mockMvc.perform(options("/api/v1/status")
                            .header(HttpHeaders.ORIGIN, CLIENT)
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type, traceparent"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, CLIENT));
        }

        @Test
        void refusesOtherOrigins() throws Exception {
            mockMvc.perform(get("/api/v1/status").header(HttpHeaders.ORIGIN, OTHER))
                    .andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        }
    }

    @Nested
    @SpringBootTest(properties = "app.cors.allowed-origins=")
    @AutoConfigureMockMvc
    class WithoutOrigins {

        @Autowired
        private MockMvc mockMvc;

        @Test
        void refusesCrossOriginRequests() throws Exception {
            mockMvc.perform(get("/api/v1/status").header(HttpHeaders.ORIGIN, CLIENT))
                    .andExpect(status().isForbidden());
        }

        @Test
        void stillServesRequestsWithoutAnOrigin() throws Exception {
            mockMvc.perform(get("/api/v1/status")).andExpect(status().isOk());
        }
    }
}
