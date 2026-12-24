package com.yesilim.controller;

import com.yesilim.model.HealthStatus;
import com.yesilim.model.Plant;
import com.yesilim.model.PlantNote;
import com.yesilim.model.PlantPhoto;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.PlantJournalService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;

/** Bitki bakım günlüğü API'si: notlar, sağlık durumu ve fotoğraf. Yalnızca kullanıcının kendi bitkileri. */
@RestController
@RequestMapping("/api/plants/{plantId}")
public class PlantJournalApiController {

    private final PlantJournalService service;

    public PlantJournalApiController(PlantJournalService service) {
        this.service = service;
    }

    public record NoteRequest(String body, HealthStatus health) {
    }

    public record NoteResponse(Long id, String body, HealthStatus health, Instant createdAt) {
        static NoteResponse of(PlantNote note) {
            return new NoteResponse(note.getId(), note.getBody(), note.getHealth(), note.getCreatedAt());
        }
    }

    public record HealthRequest(HealthStatus health) {
    }

    @GetMapping("/notes")
    public List<NoteResponse> notes(Authentication auth, @PathVariable Long plantId) {
        return service.notes(CurrentUser.id(auth), plantId).stream().map(NoteResponse::of).toList();
    }

    @PostMapping("/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse addNote(Authentication auth, @PathVariable Long plantId, @RequestBody NoteRequest request) {
        return NoteResponse.of(service.addNote(CurrentUser.id(auth), plantId, request.body(), request.health()));
    }

    @DeleteMapping("/notes/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNote(Authentication auth, @PathVariable Long plantId, @PathVariable Long noteId) {
        service.deleteNote(CurrentUser.id(auth), plantId, noteId);
    }

    @PutMapping("/health")
    public Plant setHealth(Authentication auth, @PathVariable Long plantId, @RequestBody HealthRequest request) {
        return service.setHealth(CurrentUser.id(auth), plantId, request.health());
    }

    /**
     * Fotoğrafın kendisi. Tarayıcı aynı fotoğrafı tekrar indirmesin diye yüklenme zamanından bir ETag üretilir;
     * değişmemişse 304 döner.
     */
    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo(Authentication auth, @PathVariable Long plantId, WebRequest request) {
        PlantPhoto photo = service.photo(CurrentUser.id(auth), plantId);
        String etag = "\"" + photo.getUploadedAt().toEpochMilli() + "\"";
        if (request.checkNotModified(etag)) {
            return null;
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(etag)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .body(photo.getData());
    }

    @PutMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Plant uploadPhoto(Authentication auth, @PathVariable Long plantId, @RequestParam("file") MultipartFile file) {
        try {
            return service.uploadPhoto(CurrentUser.id(auth), plantId, file.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Yüklenen dosya okunamadı", e);
        }
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(Authentication auth, @PathVariable Long plantId) {
        service.deletePhoto(CurrentUser.id(auth), plantId);
    }
}
