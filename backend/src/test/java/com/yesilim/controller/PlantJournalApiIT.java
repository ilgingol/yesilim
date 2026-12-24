package com.yesilim.controller;

import com.jayway.jsonpath.JsonPath;
import com.yesilim.repository.PlantNoteRepository;
import com.yesilim.repository.PlantPhotoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bakım günlüğü (notlar, sağlık durumu, fotoğraf) API'sinin entegrasyon testi. */
class PlantJournalApiIT extends ApiIntegrationTest {

    /** Geçerli en küçük PNG başlığı + birkaç bayt; içerik biçimi sihirli sayıdan tanınır. */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};

    @Autowired
    private PlantNoteRepository noteRepository;
    @Autowired
    private PlantPhotoRepository photoRepository;

    private String token;
    private long plantId;

    @BeforeEach
    void createPlant() throws Exception {
        token = registerAndLogin("ayse@ornek.com", "Ayşe");
        plantId = createPlant(token, "Fesleğen");
    }

    private long createPlant(String accessToken, String name) throws Exception {
        String body = mvc.perform(withToken(post("/api/plants"), accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "%s", "wateringIntervalDays": 3, "outdoor": false, "lastWatered": "%s"}
                                """, name, TODAY)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.parse(body).read("$.id", Long.class);
    }

    private MockHttpServletRequestBuilder note(String body, String health) {
        String healthJson = health == null ? "null" : "\"" + health + "\"";
        return withToken(post("/api/plants/{id}/notes", plantId), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("""
                        {"body": "%s", "health": %s}
                        """, body, healthJson));
    }

    private MockHttpServletRequestBuilder upload(long id, String filename, String declaredType, byte[] data, String accessToken) {
        return withToken(multipart(HttpMethod.PUT, "/api/plants/{id}/photo", id)
                .file(new MockMultipartFile("file", filename, declaredType, data)), accessToken);
    }

    @Test
    void newPlantIsHealthyAndHasNoPhoto() throws Exception {
        mvc.perform(withToken(get("/api/plants/{id}", plantId), token))
                .andExpect(jsonPath("$.health").value("HEALTHY"))
                .andExpect(jsonPath("$.photoUpdatedAt").value(nullValue()));
    }

    @Test
    void noteWithHealthUpdatesPlantAndNotesAreNewestFirst() throws Exception {
        mvc.perform(note("Yapraklarda sararma var", "NEEDS_ATTENTION"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.body").value("Yapraklarda sararma var"))
                .andExpect(jsonPath("$.health").value("NEEDS_ATTENTION"));
        mvc.perform(note("  Gübre verdim, izliyorum  ", null)).andExpect(status().isCreated());

        mvc.perform(withToken(get("/api/plants/{id}/notes", plantId), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].body").value("Gübre verdim, izliyorum"))
                .andExpect(jsonPath("$[0].health").value(nullValue()))
                .andExpect(jsonPath("$[1].health").value("NEEDS_ATTENTION"));
        // Durum bildirmeyen not, önceki durumu değiştirmez
        mvc.perform(withToken(get("/api/plants/{id}", plantId), token))
                .andExpect(jsonPath("$.health").value("NEEDS_ATTENTION"));
    }

    @Test
    void emptyOrTooLongNoteIsRejected() throws Exception {
        mvc.perform(note("   ", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.body").value("Not boş olamaz"));
        mvc.perform(note("a".repeat(501), null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.body").value("Not en fazla 500 karakter olabilir"));
    }

    @Test
    void noteCanBeDeletedOnlyThroughItsOwnPlant() throws Exception {
        String body = mvc.perform(note("Silinecek not", null)).andReturn().getResponse().getContentAsString();
        long noteId = JsonPath.parse(body).read("$.id", Long.class);
        long otherPlant = createPlant(token, "Aloe");

        mvc.perform(withToken(delete("/api/plants/{p}/notes/{n}", otherPlant, noteId), token))
                .andExpect(status().isNotFound());
        mvc.perform(withToken(delete("/api/plants/{p}/notes/{n}", plantId, noteId), token))
                .andExpect(status().isNoContent());
        mvc.perform(withToken(get("/api/plants/{id}/notes", plantId), token))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void healthCanBeSetDirectlyButNotThroughPlantForm() throws Exception {
        mvc.perform(withToken(put("/api/plants/{id}/health", plantId), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"health\": \"SICK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.health").value("SICK"));

        // Bitki formu sağlık durumunu değiştiremez (salt okunur alan)
        mvc.perform(withToken(put("/api/plants/{id}", plantId), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"name": "Fesleğen", "wateringIntervalDays": 3, "outdoor": false,
                                 "lastWatered": "%s", "health": "HEALTHY"}
                                """, TODAY)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.health").value("SICK"));

        mvc.perform(withToken(put("/api/plants/{id}/health", plantId), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.health").value("Sağlık durumu gerekli"));
    }

    @Test
    void plantsNeedingAttentionAppearOnToday() throws Exception {
        mvc.perform(note("Kök çürümesi şüphesi", "SICK")).andExpect(status().isCreated());

        mvc.perform(withToken(get("/api/today"), token))
                .andExpect(jsonPath("$.needsAttention", hasSize(1)))
                .andExpect(jsonPath("$.needsAttention[0].plantName").value("Fesleğen"))
                .andExpect(jsonPath("$.needsAttention[0].health").value("SICK"));
    }

    @Test
    void photoIsStoredWithDetectedTypeAndServedWithEtag() throws Exception {
        // İstemci yanlış tür bildirse de içerik PNG olduğu için PNG kaydedilir
        mvc.perform(upload(plantId, "feslegen.jpg", "image/jpeg", PNG, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUpdatedAt").value(notNullValue()));

        String etag = mvc.perform(withToken(get("/api/plants/{id}/photo", plantId), token))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache, private"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);

        mvc.perform(withToken(get("/api/plants/{id}/photo", plantId), token).header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified());
    }

    @Test
    void uploadingAgainReplacesThePhoto() throws Exception {
        mvc.perform(upload(plantId, "a.png", "image/png", PNG, token)).andExpect(status().isOk());
        mvc.perform(upload(plantId, "b.jpg", "image/jpeg", JPEG, token)).andExpect(status().isOk());

        mvc.perform(withToken(get("/api/plants/{id}/photo", plantId), token))
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(JPEG));
    }

    @Test
    void nonImageAndOversizedFilesAreRejected() throws Exception {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);
        mvc.perform(upload(plantId, "kotu.png", "image/png", svg, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.file").value("Yalnızca JPEG, PNG veya WebP fotoğraf yüklenebilir"));

        byte[] tooLarge = Arrays.copyOf(PNG, 2 * 1024 * 1024 + 1);
        mvc.perform(upload(plantId, "buyuk.png", "image/png", tooLarge, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.file").value("Fotoğraf en fazla 2 MB olabilir"));

        mvc.perform(withToken(multipart(HttpMethod.PUT, "/api/plants/{id}/photo", plantId), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.file").value("Dosya seçilmedi"));
    }

    @Test
    void photoCanBeDeleted() throws Exception {
        mvc.perform(upload(plantId, "a.png", "image/png", PNG, token)).andExpect(status().isOk());

        mvc.perform(withToken(delete("/api/plants/{id}/photo", plantId), token)).andExpect(status().isNoContent());

        mvc.perform(withToken(get("/api/plants/{id}/photo", plantId), token)).andExpect(status().isNotFound());
        mvc.perform(withToken(get("/api/plants/{id}", plantId), token))
                .andExpect(jsonPath("$.photoUpdatedAt").value(nullValue()));
    }

    @Test
    void otherUsersCannotSeeOrChangeJournal() throws Exception {
        mvc.perform(note("Özel not", "SICK")).andExpect(status().isCreated());
        mvc.perform(upload(plantId, "a.png", "image/png", PNG, token)).andExpect(status().isOk());
        String mehmet = registerAndLogin("mehmet@ornek.com", "Mehmet");

        mvc.perform(withToken(get("/api/plants/{id}/notes", plantId), mehmet)).andExpect(status().isNotFound());
        mvc.perform(withToken(get("/api/plants/{id}/photo", plantId), mehmet)).andExpect(status().isNotFound());
        mvc.perform(upload(plantId, "a.png", "image/png", PNG, mehmet)).andExpect(status().isNotFound());
        mvc.perform(withToken(delete("/api/plants/{id}/photo", plantId), mehmet)).andExpect(status().isNotFound());
        mvc.perform(withToken(put("/api/plants/{id}/health", plantId), mehmet)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"health\": \"HEALTHY\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingPlantRemovesNotesAndPhoto() throws Exception {
        mvc.perform(note("Not", null)).andExpect(status().isCreated());
        mvc.perform(upload(plantId, "a.png", "image/png", PNG, token)).andExpect(status().isOk());

        mvc.perform(withToken(delete("/api/plants/{id}", plantId), token)).andExpect(status().isNoContent());

        mvc.perform(withToken(get("/api/plants/{id}/notes", plantId), token)).andExpect(status().isNotFound());
        // Veritabanında da kalmadı (ON DELETE CASCADE)
        assertThat(noteRepository.count()).isZero();
        assertThat(photoRepository.count()).isZero();
    }

    @Test
    void requiresToken() throws Exception {
        mvc.perform(get("/api/plants/{id}/notes", plantId)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/plants/{id}/photo", plantId)).andExpect(status().isUnauthorized());
    }
}
