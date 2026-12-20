package com.yesilim.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Kullanıcının hava durumu için kullanılan konumu.
 * Şema: db/migration/V3__kullanici_konumu.sql
 */
@Embeddable
public record Location(
        @Column(name = "city_name", nullable = false, length = 100) String cityName,
        @Column(name = "latitude", nullable = false) double latitude,
        @Column(name = "longitude", nullable = false) double longitude) {

    /** Konum seçmemiş kullanıcılar için varsayılan konum. V3 migration'ındaki varsayılanlarla aynıdır. */
    public static final Location DEFAULT = new Location("İstanbul", 41.01, 28.98);
}
