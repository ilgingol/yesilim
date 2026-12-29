package com.yesilim.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Deploy sonrası sağlık kontrolünün kullandığı uçlar: giriş gerektirmez, gerçek veritabanıyla "UP" döner,
 * ayrıntı ve iç bilgi sızdırmaz. Açılmayan Actuator uçları (ortam değişkenleri, metrikler …) bulunamaz.
 */
class ActuatorIT extends ApiIntegrationTest {

    @Test
    void healthIsPublicAndUpWithTheDatabase() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void infoTellsWhichVersionIsRunning() throws Exception {
        mvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("Yeşilim"))
                .andExpect(jsonPath("$.app.commit").value("yerel"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/configprops", "/actuator/beans", "/actuator/metrics",
        "/actuator/loggers", "/actuator/heapdump", "/actuator/health/db"})
    void otherActuatorEndpointsAreNotExposed(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }
}
