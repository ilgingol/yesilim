package com.yesilim.client;

import com.yesilim.client.CitySearchClient.City;
import com.yesilim.exception.ExternalServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CitySearchClientTest {

    private MockRestServiceServer server;
    private CitySearchClient service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://geo.test");
        server = MockRestServiceServer.bindTo(builder).build();
        service = new CitySearchClient(builder.build());
    }

    @Test
    void returnsCitiesWithCoordinates() {
        server.expect(requestTo(startsWith("https://geo.test/v1/search")))
                .andExpect(queryParam("name", "Ankara"))
                .andExpect(queryParam("language", "tr"))
                .andRespond(withSuccess("""
                        {"results": [
                          {"name": "Ankara", "latitude": 39.91987, "longitude": 32.85427, "country": "Türkiye",
                           "admin1": "Ankara"},
                          {"name": "Ankara", "latitude": 7.5, "longitude": 80.1, "country": "Sri Lanka"}
                        ]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(service.search(" Ankara ")).containsExactly(
                new City("Ankara", "Ankara", "Türkiye", 39.91987, 32.85427),
                new City("Ankara", null, "Sri Lanka", 7.5, 80.1));
        server.verify();
    }

    @Test
    void noMatchGivesEmptyList() {
        server.expect(requestTo(startsWith("https://geo.test/v1/search")))
                .andRespond(withSuccess("{\"generationtime_ms\": 0.4}", MediaType.APPLICATION_JSON));

        assertThat(service.search("Zzzyx")).isEmpty();
    }

    @Test
    void serviceErrorIsReported() {
        server.expect(requestTo(startsWith("https://geo.test/v1/search")))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> service.search("Ankara")).isInstanceOf(ExternalServiceException.class);
    }
}
