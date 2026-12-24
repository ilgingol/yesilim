package com.yesilim.controller;

import com.yesilim.security.CurrentUser;
import com.yesilim.service.AdviceService;
import com.yesilim.service.AdviceService.QuestionView;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Kullanıcının bahçıvana sorduğu sorular. Yalnızca kendi bitkileri ve kendi soruları. */
@RestController
public class QuestionApiController {

    private final AdviceService service;

    public QuestionApiController(AdviceService service) {
        this.service = service;
    }

    public record AskRequest(String body) {
    }

    @PostMapping("/api/plants/{plantId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionView ask(Authentication auth, @PathVariable Long plantId, @RequestBody AskRequest request) {
        return service.ask(CurrentUser.id(auth), plantId, request.body());
    }

    @GetMapping("/api/questions")
    public List<QuestionView> mine(Authentication auth) {
        return service.mine(CurrentUser.id(auth));
    }

    @PostMapping("/api/questions/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllSeen(Authentication auth) {
        service.markAllSeen(CurrentUser.id(auth));
    }

    @PostMapping("/api/questions/{id}/apply")
    public QuestionView apply(Authentication auth, @PathVariable Long id) {
        return service.applySuggestion(CurrentUser.id(auth), id);
    }

    @DeleteMapping("/api/questions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(Authentication auth, @PathVariable Long id) {
        service.withdraw(CurrentUser.id(auth), id);
    }
}
