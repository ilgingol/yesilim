package com.yesilim.controller;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.Plant;
import com.yesilim.repository.CareEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Takvim ve istatistik API'lerinin entegrasyon testi. Geçmiş bakım kayıtları doğrudan veritabanına yazılır;
 * "bugün" sabit {@link #TODAY} (15 Nisan 2026, Çarşamba, ilkbahar).
 */
class InsightsApiIT extends ApiIntegrationTest {

    @Autowired
    private CareEventRepository careEventRepository;

    private String token;
    private long plantId;

    @BeforeEach
    void createPlantWithHistory() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
        String body = mvc.perform(withToken(post("/api/plants"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Fesleğen", "wateringIntervalDays": 4, "outdoor": false, "lastWatered": "%s"}
                                """, LocalDate.of(2026, 4, 13))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        plantId = JsonPath.parse(body).read("$.id", Long.class);

        Plant plant = plantRepository.findById(plantId).orElseThrow();
        for (String date : new String[]{"2026-03-20", "2026-03-28", "2026-04-01", "2026-04-05", "2026-04-10", "2026-04-13"}) {
            careEventRepository.save(new CareEvent(plant, CareType.WATERED, LocalDate.parse(date), Instant.EPOCH));
        }
        careEventRepository.save(new CareEvent(plant, CareType.FERTILIZED, LocalDate.parse("2026-04-05"), Instant.EPOCH));
    }

    @Test
    void currentMonthShowsDoneAndPlannedCare() throws Exception {
        mvc.perform(withToken(get("/api/calendar"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-04"))
                .andExpect(jsonPath("$.today").value("2026-04-15"))
                .andExpect(jsonPath("$.entries[?(@.status == 'DONE' && @.type == 'WATERED')].date")
                        .value(contains("2026-04-01", "2026-04-05", "2026-04-10", "2026-04-13")))
                .andExpect(jsonPath("$.entries[?(@.status == 'DONE' && @.type == 'FERTILIZED')].date")
                        .value(contains("2026-04-05")))
                // Son sulama 13 Nisan, aralık 4 gün: 17, 21, 25, 29 Nisan
                .andExpect(jsonPath("$.entries[?(@.status == 'PLANNED')].date")
                        .value(contains("2026-04-17", "2026-04-21", "2026-04-25", "2026-04-29")))
                .andExpect(jsonPath("$.entries[0].plantName").value("Fesleğen"))
                .andExpect(jsonPath("$.entries[0].plantId").value(plantId));
    }

    @Test
    void pastMonthHasOnlyDoneEntries() throws Exception {
        mvc.perform(withToken(get("/api/calendar").param("month", "2026-03"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries", hasSize(2)))
                .andExpect(jsonPath("$.entries[*].status").value(contains("DONE", "DONE")));
    }

    @Test
    void invalidOrTooDistantMonthIsRejected() throws Exception {
        mvc.perform(withToken(get("/api/calendar").param("month", "2027-05"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.month").exists());
        mvc.perform(withToken(get("/api/calendar").param("month", "nisan"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void statisticsSummariseThePeriod() throws Exception {
        mvc.perform(withToken(post("/api/plants/{id}/notes", plantId), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": \"Yeni yaprak çıkardı\"}"))
                .andExpect(status().isCreated());

        mvc.perform(withToken(get("/api/stats"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodDays").value(30))
                .andExpect(jsonPath("$.from").value("2026-03-17"))
                .andExpect(jsonPath("$.to").value("2026-04-15"))
                .andExpect(jsonPath("$.plantCount").value(1))
                .andExpect(jsonPath("$.wateredCount").value(6))
                .andExpect(jsonPath("$.fertilizedCount").value(1))
                .andExpect(jsonPath("$.noteCount").value(1))
                // 20 Mart'ın öncesi bilinmiyor; 28 Mart 8 gün sonra (gecikmiş), diğer 4 sulama zamanında: 4/5
                .andExpect(jsonPath("$.onTimePercent").value(80))
                .andExpect(jsonPath("$.overdueNow").value(0))
                .andExpect(jsonPath("$.health.HEALTHY").value(1))
                .andExpect(jsonPath("$.health.SICK").value(0))
                // 30 gün: her güne bir sütun
                .andExpect(jsonPath("$.activityUnit").value("DAY"))
                .andExpect(jsonPath("$.activity", hasSize(30)))
                .andExpect(jsonPath("$.activity[0].start").value("2026-03-17"))
                .andExpect(jsonPath("$.activity[29].end").value("2026-04-15"))
                .andExpect(jsonPath("$.activity[27].start").value("2026-04-13"))
                .andExpect(jsonPath("$.activity[27].watered").value(1))
                .andExpect(jsonPath("$.activity[19].fertilized").value(1))
                .andExpect(jsonPath("$.plants[0].plantName").value("Fesleğen"))
                .andExpect(jsonPath("$.plants[0].watered").value(6))
                .andExpect(jsonPath("$.plants[0].onTimePercent").value(80));
    }

    @Test
    void shorterPeriodCountsOnlyItsDays() throws Exception {
        mvc.perform(withToken(get("/api/stats").param("days", "7"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-04-09"))
                .andExpect(jsonPath("$.wateredCount").value(2))
                .andExpect(jsonPath("$.fertilizedCount").value(0))
                .andExpect(jsonPath("$.onTimePercent").value(100));
    }

    @Test
    void longerPeriodsGroupTheChartByWeekOrMonth() throws Exception {
        mvc.perform(withToken(get("/api/stats").param("days", "90"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activityUnit").value("WEEK"))
                .andExpect(jsonPath("$.activity", hasSize(14)))
                .andExpect(jsonPath("$.activity[13].start").value("2026-04-13"))
                .andExpect(jsonPath("$.activity[13].watered").value(1));
        mvc.perform(withToken(get("/api/stats").param("days", "365"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activityUnit").value("MONTH"))
                .andExpect(jsonPath("$.activity", hasSize(13)))
                .andExpect(jsonPath("$.activity[11].start").value("2026-03-01"))
                .andExpect(jsonPath("$.activity[11].watered").value(2))
                .andExpect(jsonPath("$.activity[12].watered").value(4))
                .andExpect(jsonPath("$.activity[12].fertilized").value(1));
    }

    @Test
    void invalidPeriodIsRejected() throws Exception {
        mvc.perform(withToken(get("/api/stats").param("days", "3"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.days").value("Dönem 7 ile 365 gün arasında olmalı"));
        mvc.perform(withToken(get("/api/stats").param("days", "400"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void usersSeeOnlyTheirOwnCalendarAndStatistics() throws Exception {
        String mehmet = registerAndLogin("mehmet@ornek.com", "Mehmet");

        mvc.perform(withToken(get("/api/calendar"), mehmet))
                .andExpect(jsonPath("$.entries", hasSize(0)));
        mvc.perform(withToken(get("/api/stats"), mehmet))
                .andExpect(jsonPath("$.plantCount").value(0))
                .andExpect(jsonPath("$.wateredCount").value(0))
                .andExpect(jsonPath("$.onTimePercent").value(nullValue()))
                .andExpect(jsonPath("$.plants", hasSize(0)));
    }

    @Test
    void requiresToken() throws Exception {
        mvc.perform(get("/api/calendar")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/stats")).andExpect(status().isUnauthorized());
    }
}
