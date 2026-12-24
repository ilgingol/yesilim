package com.yesilim.controller;

import com.yesilim.dto.request.PlantRequest;
import com.yesilim.dto.response.CareEventResponse;
import com.yesilim.dto.response.PlantResponse;
import com.yesilim.dto.response.PlantWithPlanResponse;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.PlantService;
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
    public List<PlantWithPlanResponse> list(Authentication auth) {
        return service.listWithPlans(CurrentUser.id(auth)).stream().map(PlantWithPlanResponse::of).toList();
    }

    @GetMapping("/{id}")
    public PlantResponse get(Authentication auth, @PathVariable Long id) {
        return PlantResponse.of(service.get(CurrentUser.id(auth), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlantResponse create(Authentication auth, @Valid @RequestBody PlantRequest request) {
        return PlantResponse.of(service.create(CurrentUser.id(auth), request.toPlant()));
    }

    @GetMapping("/{id}/history")
    public List<CareEventResponse> history(Authentication auth, @PathVariable Long id) {
        return service.history(CurrentUser.id(auth), id).stream().map(CareEventResponse::of).toList();
    }

    @PutMapping("/{id}")
    public PlantResponse update(Authentication auth, @PathVariable Long id, @Valid @RequestBody PlantRequest request) {
        return PlantResponse.of(service.update(CurrentUser.id(auth), id, request.toPlant()));
    }

    @PostMapping("/{id}/water")
    public PlantResponse water(Authentication auth, @PathVariable Long id) {
        return PlantResponse.of(service.markWatered(CurrentUser.id(auth), id));
    }

    @PostMapping("/{id}/fertilize")
    public PlantResponse fertilize(Authentication auth, @PathVariable Long id) {
        return PlantResponse.of(service.markFertilized(CurrentUser.id(auth), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        service.delete(CurrentUser.id(auth), id);
    }
}
