package com.yesilim.web;

import com.yesilim.model.Plant;
import com.yesilim.service.PlantService;
import com.yesilim.service.PlantService.PlantWithPlan;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/** JSON API: entegrasyon testleri ve ileride AI test ajanı bu uçları kullanacak. */
@RestController
@RequestMapping("/api/plants")
public class PlantApiController {

    private final PlantService service;

    public PlantApiController(PlantService service) {
        this.service = service;
    }

    @GetMapping
    public List<PlantWithPlan> list() {
        return service.listWithPlans();
    }

    @GetMapping("/{id}")
    public Plant get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Plant create(@Valid @RequestBody Plant plant) {
        plant.setId(null);
        return service.save(plant);
    }

    @PostMapping("/{id}/water")
    public Plant water(@PathVariable Long id) {
        return service.markWatered(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> notFound(NoSuchElementException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
    }
}
