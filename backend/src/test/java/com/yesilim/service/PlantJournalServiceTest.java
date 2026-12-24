package com.yesilim.service;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.HealthStatus;
import com.yesilim.model.Plant;
import com.yesilim.model.PlantNote;
import com.yesilim.model.PlantPhoto;
import com.yesilim.repository.PlantNoteRepository;
import com.yesilim.repository.PlantPhotoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Bakım günlüğü: not doğrulama, sağlık durumu ve fotoğrafın içeriğe göre kabulü. Veritabanı sahte nesnedir. */
class PlantJournalServiceTest {

    private static final Instant NOW = Instant.parse("2026-04-15T09:00:00Z");
    private static final long OWNER = 1L;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    private final PlantService plantService = mock(PlantService.class);
    private final PlantNoteRepository notes = mock(PlantNoteRepository.class);
    private final PlantPhotoRepository photos = mock(PlantPhotoRepository.class);
    private final PlantJournalService service = new PlantJournalService(plantService, notes, photos,
            Clock.fixed(NOW, ZoneOffset.UTC));
    private Plant plant;

    @BeforeEach
    void setUp() {
        plant = new Plant("Fesleğen", null, 2, false, LocalDate.of(2026, 4, 10));
        plant.setId(5L);
        when(plantService.get(OWNER, 5L)).thenReturn(plant);
        when(plantService.get(OWNER, 6L)).thenThrow(new NoSuchElementException("Bitki bulunamadı: 6"));
        when(notes.save(any(PlantNote.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void noteIsTrimmedAndHealthUpdatesThePlant() {
        PlantNote note = service.addNote(OWNER, 5L, "  Yaprakları sarardı ", HealthStatus.SICK);

        assertThat(note.getBody()).isEqualTo("Yaprakları sarardı");
        assertThat(note.getHealth()).isEqualTo(HealthStatus.SICK);
        assertThat(note.getCreatedAt()).isEqualTo(NOW);
        assertThat(plant.getHealth()).isEqualTo(HealthStatus.SICK);
    }

    @Test
    void noteWithoutHealthLeavesThePlantAsItIs() {
        plant.setHealth(HealthStatus.NEEDS_ATTENTION);

        service.addNote(OWNER, 5L, "Saksısını değiştirdim", null);

        assertThat(plant.getHealth()).isEqualTo(HealthStatus.NEEDS_ATTENTION);
    }

    @Test
    void emptyOrTooLongNoteIsRejected() {
        assertThatThrownBy(() -> service.addNote(OWNER, 5L, "  ", null)).hasMessage("Not boş olamaz");
        assertThatThrownBy(() -> service.addNote(OWNER, 5L, null, null)).hasMessage("Not boş olamaz");
        assertThatThrownBy(() -> service.addNote(OWNER, 5L, "a".repeat(PlantNote.MAX_LENGTH + 1), null))
                .isInstanceOf(InvalidFieldException.class).hasMessage("Not en fazla 500 karakter olabilir");
        assertThat(service.addNote(OWNER, 5L, "a".repeat(PlantNote.MAX_LENGTH), null).getBody()).hasSize(500);
    }

    @Test
    void someoneElsesPlantIsNeverTouched() {
        assertThatThrownBy(() -> service.addNote(OWNER, 6L, "Not", HealthStatus.SICK)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.uploadPhoto(OWNER, 6L, PNG)).isInstanceOf(NoSuchElementException.class);
        verify(notes, never()).save(any());
        verify(photos, never()).save(any());
    }

    @Test
    void notesAreListedForTheOwnersPlant() {
        PlantNote note = new PlantNote(plant, "Not", null, NOW);
        when(notes.findTop50ByPlantIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(List.of(note));

        assertThat(service.notes(OWNER, 5L)).containsExactly(note);
    }

    @Test
    void noteIsDeletedOnlyFromItsOwnPlant() {
        PlantNote note = new PlantNote(plant, "Not", null, NOW);
        when(notes.findByIdAndPlantId(3L, 5L)).thenReturn(Optional.of(note));
        when(notes.findByIdAndPlantId(4L, 5L)).thenReturn(Optional.empty());

        service.deleteNote(OWNER, 5L, 3L);
        verify(notes).delete(note);
        assertThatThrownBy(() -> service.deleteNote(OWNER, 5L, 4L)).hasMessage("Not bulunamadı: 4");
    }

    @Test
    void healthIsRequiredWhenSetDirectly() {
        assertThatThrownBy(() -> service.setHealth(OWNER, 5L, null))
                .isInstanceOf(InvalidFieldException.class).hasMessage("Sağlık durumu gerekli");
        assertThat(service.setHealth(OWNER, 5L, HealthStatus.HEALTHY).getHealth()).isEqualTo(HealthStatus.HEALTHY);
    }

    @Test
    void firstPhotoIsStoredWithTheTypeDetectedFromItsContent() {
        when(photos.findById(5L)).thenReturn(Optional.empty());

        service.uploadPhoto(OWNER, 5L, PNG);

        ArgumentCaptor<PlantPhoto> saved = ArgumentCaptor.forClass(PlantPhoto.class);
        verify(photos).save(saved.capture());
        assertThat(saved.getValue().getContentType()).isEqualTo("image/png");
        assertThat(saved.getValue().getPlantId()).isEqualTo(5L);
        assertThat(plant.getPhotoUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void newPhotoReplacesTheOldOne() {
        PlantPhoto old = new PlantPhoto(5L, "image/jpeg", new byte[] {1, 2}, NOW.minusSeconds(3600));
        when(photos.findById(5L)).thenReturn(Optional.of(old));

        service.uploadPhoto(OWNER, 5L, PNG);

        verify(photos).save(old);
        assertThat(old.getContentType()).isEqualTo("image/png");
        assertThat(old.getUploadedAt()).isEqualTo(NOW);
    }

    @Test
    void emptyTooLargeOrUnknownFilesAreRejected() {
        assertThatThrownBy(() -> service.uploadPhoto(OWNER, 5L, new byte[0])).hasMessage("Fotoğraf dosyası boş");
        assertThatThrownBy(() -> service.uploadPhoto(OWNER, 5L, null)).hasMessage("Fotoğraf dosyası boş");
        assertThatThrownBy(() -> service.uploadPhoto(OWNER, 5L, new byte[PlantJournalService.MAX_PHOTO_BYTES + 1]))
                .hasMessage("Fotoğraf en fazla 2 MB olabilir");
        assertThatThrownBy(() -> service.uploadPhoto(OWNER, 5L, "GIF89a...".getBytes()))
                .hasMessage("Yalnızca JPEG, PNG veya WebP fotoğraf yüklenebilir");
        verify(photos, never()).save(any());
    }

    @Test
    void photoIsReadAndDeleted() {
        PlantPhoto photo = new PlantPhoto(5L, "image/png", PNG, NOW);
        when(photos.findById(5L)).thenReturn(Optional.of(photo));
        assertThat(service.photo(OWNER, 5L)).isSameAs(photo);

        plant.setPhotoUpdatedAt(NOW);
        service.deletePhoto(OWNER, 5L);
        verify(photos).deleteById(5L);
        assertThat(plant.getPhotoUpdatedAt()).isNull();

        when(photos.findById(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.photo(OWNER, 5L)).hasMessage("Bu bitkinin fotoğrafı yok");
    }
}
