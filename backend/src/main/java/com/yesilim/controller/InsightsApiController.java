package com.yesilim.controller;

import com.yesilim.security.CurrentUser;
import com.yesilim.service.CalendarService;
import com.yesilim.service.CalendarService.CalendarMonth;
import com.yesilim.service.StatisticsService;
import com.yesilim.service.StatisticsService.Statistics;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.YearMonth;

/** Bakım takvimi ve istatistikleri. */
@RestController
public class InsightsApiController {

    private final CalendarService calendarService;
    private final StatisticsService statisticsService;
    private final Clock clock;

    public InsightsApiController(CalendarService calendarService, StatisticsService statisticsService, Clock clock) {
        this.calendarService = calendarService;
        this.statisticsService = statisticsService;
        this.clock = clock;
    }

    /** Bir ayın takvimi; ay verilmezse içinde bulunulan ay. Biçim: {@code 2026-12}. */
    @GetMapping("/api/calendar")
    public CalendarMonth calendar(Authentication auth,
                                  @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return calendarService.month(CurrentUser.id(auth), month == null ? YearMonth.now(clock) : month);
    }

    /** Son {@code days} günün (varsayılan 30) bakım istatistikleri. */
    @GetMapping("/api/stats")
    public Statistics statistics(Authentication auth, @RequestParam(defaultValue = "30") int days) {
        return statisticsService.statistics(CurrentUser.id(auth), days);
    }
}
