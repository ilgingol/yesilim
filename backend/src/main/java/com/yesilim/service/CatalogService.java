package com.yesilim.service;

import com.yesilim.dto.request.SpeciesRequest;
import com.yesilim.exception.InvalidFieldException;
import com.yesilim.exception.SpeciesInUseException;
import com.yesilim.model.PlantSpecies;
import com.yesilim.repository.PlantRepository;
import com.yesilim.repository.PlantSpeciesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.zip.CRC32;

/** Bitki kataloğu: herkese açık sorgular ve bahçıvanın düzenleme işlemleri. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    /** Türkçe alfabetik sıra (Ç, Ş, Ü… doğru yerde); veritabanının sıralama ayarından bağımsızdır. */
    private static final Comparator<PlantSpecies> TURKISH_ORDER =
            Comparator.comparing(PlantSpecies::getCommonName, Collator.getInstance(Locale.forLanguageTag("tr-TR")));
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

    private final PlantSpeciesRepository repository;
    private final PlantRepository plantRepository;

    public CatalogService(PlantSpeciesRepository repository, PlantRepository plantRepository) {
        this.repository = repository;
        this.plantRepository = plantRepository;
    }

    public List<PlantSpecies> all() {
        return repository.findAll().stream().sorted(TURKISH_ORDER).toList();
    }

    public boolean exists(Long id) {
        return repository.existsById(id);
    }

    /**
     * Kataloğun içeriğinden türetilen sürüm (ETag için). Bahçıvan bir türü değiştirdiğinde değişir; böylece
     * tarayıcılar güncel kataloğu hemen alır, değişmediyse yeniden indirmez.
     */
    public String version() {
        CRC32 crc = new CRC32();
        for (PlantSpecies s : all()) {
            String row = String.join("|", String.valueOf(s.getId()), s.getSlug(), s.getCommonName(),
                    s.getScientificName(), s.getCategory().name(), String.valueOf(s.getWateringIntervalDays()),
                    String.valueOf(s.getFertilizingIntervalDays()), s.getLight().name(), s.getDifficulty().name(),
                    String.valueOf(s.isToxicToPets()), String.valueOf(s.isOutdoorFriendly()), s.getCareTip());
            crc.update(row.getBytes(StandardCharsets.UTF_8));
            crc.update('\n');
        }
        return Long.toHexString(crc.getValue());
    }

    @Transactional
    public PlantSpecies create(SpeciesRequest request) {
        requireUniqueName(request.commonName(), null);
        return repository.save(new PlantSpecies(uniqueSlug(request.commonName()), request));
    }

    @Transactional
    public PlantSpecies update(long id, SpeciesRequest request) {
        PlantSpecies species = find(id);
        requireUniqueName(request.commonName(), id);
        species.apply(request);
        return species;
    }

    /** Hiçbir bitkinin bağlı olmadığı türü siler; bağlı bitki varsa {@link SpeciesInUseException}. */
    @Transactional
    public void delete(long id) {
        PlantSpecies species = find(id);
        long plants = plantRepository.countBySpeciesId(id);
        if (plants > 0) {
            throw new SpeciesInUseException(plants);
        }
        repository.delete(species);
    }

    private PlantSpecies find(long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Tür bulunamadı"));
    }

    private void requireUniqueName(String name, Long exceptId) {
        String wanted = name.trim().toLowerCase(TURKISH);
        boolean taken = repository.findAll().stream()
                .anyMatch(s -> !s.getId().equals(exceptId) && s.getCommonName().toLowerCase(TURKISH).equals(wanted));
        if (taken) {
            throw new InvalidFieldException("commonName", "Bu adda bir tür zaten var");
        }
    }

    private String uniqueSlug(String name) {
        String base = slugify(name);
        String slug = base;
        for (int i = 2; repository.existsBySlug(slug); i++) {
            slug = base + "-" + i;
        }
        return slug;
    }

    /** "Çin Gülü" → "cin-gulu". Türkçe harfler ASCII karşılıklarına çevrilir; boş kalırsa "tur". */
    static String slugify(String name) {
        String ascii = name.trim().toLowerCase(TURKISH).replace('ı', 'i');
        ascii = Normalizer.normalize(ascii, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        if (slug.length() > 45) {
            slug = slug.substring(0, 45).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? "tur" : slug;
    }
}
