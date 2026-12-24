package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.ImageType;
import com.yesilim.model.Plant;
import com.yesilim.model.PlantNote;
import com.yesilim.model.PlantPhoto;
import com.yesilim.repository.PlantNoteRepository;
import com.yesilim.repository.PlantPhotoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Bitkinin bakım günlüğü: notlar, sağlık durumu ve fotoğraf.
 * Tüm işlemler önce bitkinin kullanıcıya ait olduğunu doğrular (başkasının bitkisi "bulunamadı" sayılır).
 */
@Service
@Transactional
public class PlantJournalService {

    /** En büyük fotoğraf boyutu: 2 MB (V8'deki kısıtla aynı). */
    public static final int MAX_PHOTO_BYTES = 2 * 1024 * 1024;

    private final PlantService plantService;
    private final PlantNoteRepository noteRepository;
    private final PlantPhotoRepository photoRepository;
    private final Clock clock;

    public PlantJournalService(PlantService plantService, PlantNoteRepository noteRepository,
                               PlantPhotoRepository photoRepository, Clock clock) {
        this.plantService = plantService;
        this.noteRepository = noteRepository;
        this.photoRepository = photoRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PlantNote> notes(long ownerId, Long plantId) {
        Plant plant = plantService.get(ownerId, plantId);
        return noteRepository.findTop50ByPlantIdOrderByCreatedAtDescIdDesc(plant.getId());
    }

    /** Not ekler; sağlık durumu da bildirildiyse bitkinin durumunu günceller. */
    public PlantNote addNote(long ownerId, Long plantId, String body, HealthStatus health) {
        Plant plant = plantService.get(ownerId, plantId);
        String text = body == null ? "" : body.strip();
        if (text.isEmpty()) {
            throw new InvalidFieldException("body", "Not boş olamaz");
        }
        if (text.length() > PlantNote.MAX_LENGTH) {
            throw new InvalidFieldException("body", "Not en fazla " + PlantNote.MAX_LENGTH + " karakter olabilir");
        }
        if (health != null) {
            plant.setHealth(health);
        }
        return noteRepository.save(new PlantNote(plant, text, health, clock.instant()));
    }

    public void deleteNote(long ownerId, Long plantId, Long noteId) {
        Plant plant = plantService.get(ownerId, plantId);
        PlantNote note = noteRepository.findByIdAndPlantId(noteId, plant.getId())
                .orElseThrow(() -> new NoSuchElementException("Not bulunamadı: " + noteId));
        noteRepository.delete(note);
    }

    public Plant setHealth(long ownerId, Long plantId, HealthStatus health) {
        if (health == null) {
            throw new InvalidFieldException("health", "Sağlık durumu gerekli");
        }
        Plant plant = plantService.get(ownerId, plantId);
        plant.setHealth(health);
        return plant;
    }

    @Transactional(readOnly = true)
    public PlantPhoto photo(long ownerId, Long plantId) {
        Plant plant = plantService.get(ownerId, plantId);
        return photoRepository.findById(plant.getId())
                .orElseThrow(() -> new NoSuchElementException("Bu bitkinin fotoğrafı yok"));
    }

    /** Fotoğrafı yükler veya değiştirir. Biçim dosyanın içeriğinden belirlenir. */
    public Plant uploadPhoto(long ownerId, Long plantId, byte[] data) {
        Plant plant = plantService.get(ownerId, plantId);
        if (data == null || data.length == 0) {
            throw new InvalidFieldException("file", "Fotoğraf dosyası boş");
        }
        if (data.length > MAX_PHOTO_BYTES) {
            throw new InvalidFieldException("file", "Fotoğraf en fazla 2 MB olabilir");
        }
        ImageType type = ImageType.detect(data)
                .orElseThrow(() -> new InvalidFieldException("file", "Yalnızca JPEG, PNG veya WebP fotoğraf yüklenebilir"));
        var now = clock.instant();
        PlantPhoto photo = photoRepository.findById(plant.getId())
                .map(existing -> {
                    existing.replace(type.mediaType(), data, now);
                    return existing;
                })
                .orElseGet(() -> new PlantPhoto(plant.getId(), type.mediaType(), data, now));
        photoRepository.save(photo);
        plant.setPhotoUpdatedAt(now);
        return plant;
    }

    public void deletePhoto(long ownerId, Long plantId) {
        Plant plant = plantService.get(ownerId, plantId);
        photoRepository.deleteById(plant.getId());
        plant.setPhotoUpdatedAt(null);
    }
}
