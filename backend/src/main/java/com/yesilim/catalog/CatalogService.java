package com.yesilim.catalog;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Bitki kataloğu sorguları. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    /** Türkçe alfabetik sıra (Ç, Ş, Ü… doğru yerde); veritabanının sıralama ayarından bağımsızdır. */
    private static final Comparator<PlantSpecies> TURKISH_ORDER =
            Comparator.comparing(PlantSpecies::getCommonName, Collator.getInstance(Locale.forLanguageTag("tr-TR")));

    private final PlantSpeciesRepository repository;

    public CatalogService(PlantSpeciesRepository repository) {
        this.repository = repository;
    }

    public List<PlantSpecies> all() {
        return repository.findAll().stream().sorted(TURKISH_ORDER).toList();
    }

    public boolean exists(Long id) {
        return repository.existsById(id);
    }
}
