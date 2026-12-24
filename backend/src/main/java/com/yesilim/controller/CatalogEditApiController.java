package com.yesilim.controller;

import com.yesilim.dto.request.SpeciesRequest;
import com.yesilim.dto.response.SpeciesResponse;
import com.yesilim.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Katalog düzenleme: tür ekleme, düzenleme ve silme. Yalnızca bahçıvan rolü erişebilir (SecurityConfig).
 * Kataloğu okumak için herkese açık {@code GET /api/species} kullanılır.
 */
@RestController
@RequestMapping("/api/catalog/species")
public class CatalogEditApiController {

    private final CatalogService catalogService;

    public CatalogEditApiController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SpeciesResponse create(@Valid @RequestBody SpeciesRequest request) {
        return SpeciesResponse.of(catalogService.create(request));
    }

    @PutMapping("/{id}")
    public SpeciesResponse update(@PathVariable long id, @Valid @RequestBody SpeciesRequest request) {
        return SpeciesResponse.of(catalogService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        catalogService.delete(id);
    }
}
