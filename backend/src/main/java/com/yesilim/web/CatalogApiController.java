package com.yesilim.web;

import com.yesilim.catalog.CatalogService;
import com.yesilim.catalog.PlantSpecies;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/** Bitki kataloğu. Referans verisi seyrek değiştiği için tarayıcıda 1 saat önbelleğe alınabilir. */
@RestController
public class CatalogApiController {

    private final CatalogService catalogService;

    public CatalogApiController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/api/species")
    public ResponseEntity<List<PlantSpecies>> species() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(catalogService.all());
    }
}
