package com.yesilim.controller;

import com.yesilim.model.CareEvent;
import com.yesilim.model.CareType;
import com.yesilim.model.Plant;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.PlantService;
import com.yesilim.service.PlantService.PlantWithPlan;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Bitki API'si. Tüm uçlar JWT ile kimlik doğrulaması gerektirir ve yalnızca kullanıcının kendi bitkileriyle çalışır. */
@RestController
@RequestMapping("/api/plants")
public class PlantApiController {

    private final PlantService service;

    public PlantApiController(PlantService service) {
        this.service = service;
    }

    @GetMapping
    public List<PlantWithPlan> list(Authentication auth) {
        return service.listWithPlans(CurrentUser.id(auth));
    }

    @GetMapping("/{id}")
    public Plant get(Authentication auth, @PathVariable Long id) {
        return service.get(CurrentUser.id(auth), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Plant create(Authentication auth, @Valid @RequestBody Plant plant) {
        return service.create(CurrentUser.id(auth), plant);
    }

    /** Bakım geçmişindeki tek kayıt. */
    public record CareEventResponse(Long id, CareType type, LocalDate date) {
        static CareEventResponse of(CareEvent event) {
            return new CareEventResponse(event.getId(), event.getType(), event.getOccurredOn());
        }
    }

    @GetMapping("/{id}/history")
    public List<CareEventResponse> history(Authentication auth, @PathVariable Long id) {
        return service.history(CurrentUser.id(auth), id).stream().map(CareEventResponse::of).toList();
    }

    @PutMapping("/{id}")
    public Plant update(Authentication auth, @PathVariable Long id, @Valid @RequestBody Plant plant) {
        return service.update(CurrentUser.id(auth), id, plant);
    }

    @PostMapping("/{id}/water")
    public Plant water(Authentication auth, @PathVariable Long id) {
        return service.markWatered(CurrentUser.id(auth), id);
    }

    @PostMapping("/{id}/fertilize")
    public Plant fertilize(Authentication auth, @PathVariable Long id) {
        return service.markFertilized(CurrentUser.id(auth), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        service.delete(CurrentUser.id(auth), id);
    }
}
