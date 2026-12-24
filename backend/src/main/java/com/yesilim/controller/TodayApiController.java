package com.yesilim.controller;

import com.yesilim.security.CurrentUser;
import com.yesilim.service.TodayService;
import com.yesilim.service.TodayService.TodaySummary;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Bugün" paneli: bugünkü bakım işleri, yaklaşanlar ve hava durumu. */
@RestController
public class TodayApiController {

    private final TodayService todayService;

    public TodayApiController(TodayService todayService) {
        this.todayService = todayService;
    }

    @GetMapping("/api/today")
    public TodaySummary today(Authentication auth) {
        return todayService.summary(CurrentUser.id(auth));
    }
}
