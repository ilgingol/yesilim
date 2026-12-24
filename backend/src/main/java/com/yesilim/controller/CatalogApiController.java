package com.yesilim.controller;

import com.yesilim.dto.response.SpeciesResponse;
import com.yesilim.service.CatalogService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import java.util.List;

/**
 * Bitki kataloğu. Bahçıvan düzenleyebildiği için süreli önbellek yerine ETag kullanılır: tarayıcı her seferinde
 * sorar, katalog değişmediyse gövdesiz 304 alır; değiştiyse güncel listeyi hemen görür.
 */
@RestController
public class CatalogApiController {

    private final CatalogService catalogService;

    public CatalogApiController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/api/species")
    public ResponseEntity<List<SpeciesResponse>> species(WebRequest request) {
        String etag = "\"" + catalogService.version() + "\"";
        if (request.checkNotModified(etag)) {
            return null; // 304 Not Modified; yanıtı Spring tamamlar.
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(etag)
                .body(catalogService.all().stream().map(SpeciesResponse::of).toList());
    }
}
