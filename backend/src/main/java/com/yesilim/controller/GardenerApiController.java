package com.yesilim.controller;

import com.yesilim.model.PlantPhoto;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.AdviceService;
import com.yesilim.service.AdviceService.GardenerQuestion;
import com.yesilim.service.AdviceService.GardenerQuestionDetail;
import com.yesilim.service.AdviceService.QuestionView;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Bahçıvan paneli: gelen sorular ve yanıtlar. Yetki SecurityConfig'de denetlenir (yalnızca bahçıvan). */
@RestController
@RequestMapping("/api/gardener/questions")
public class GardenerApiController {

    private final AdviceService service;

    public GardenerApiController(AdviceService service) {
        this.service = service;
    }

    public record AnswerRequest(String diagnosis, String answer, Integer suggestedIntervalDays) {
    }

    @GetMapping
    public List<GardenerQuestion> list(@RequestParam(defaultValue = "false") boolean answered) {
        return service.forGardener(answered);
    }

    @GetMapping("/{id}")
    public GardenerQuestionDetail detail(@PathVariable Long id) {
        return service.detail(id);
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id) {
        PlantPhoto photo = service.photo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .cacheControl(CacheControl.noStore())
                .body(photo.getData());
    }

    @PutMapping("/{id}/answer")
    public QuestionView answer(Authentication auth, @PathVariable Long id, @RequestBody AnswerRequest request) {
        return service.answer(CurrentUser.id(auth), id, request.diagnosis(), request.answer(), request.suggestedIntervalDays());
    }
}
