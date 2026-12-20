package com.yesilim.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Bitkinin fotoğrafı (bitki başına bir tane). Veritabanında saklanır: bulut sunucularının dosya sistemi kalıcı
 * değildir ve yedekleme/silme bitkiyle birlikte tek yerden yönetilir. Şema: db/migration/V8__notlar_saglik_fotograf.sql
 */
@Entity
@Table(name = "plant_photo")
public class PlantPhoto {

    @Id
    @Column(name = "plant_id")
    private Long plantId;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false)
    private byte[] data;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    protected PlantPhoto() {
    }

    public PlantPhoto(Long plantId, String contentType, byte[] data, Instant uploadedAt) {
        this.plantId = plantId;
        replace(contentType, data, uploadedAt);
    }

    public final void replace(String contentType, byte[] data, Instant uploadedAt) {
        this.contentType = contentType;
        this.data = data;
        this.sizeBytes = data.length;
        this.uploadedAt = uploadedAt;
    }

    public Long getPlantId() { return plantId; }

    public String getContentType() { return contentType; }

    public byte[] getData() { return data; }

    public int getSizeBytes() { return sizeBytes; }

    public Instant getUploadedAt() { return uploadedAt; }
}
