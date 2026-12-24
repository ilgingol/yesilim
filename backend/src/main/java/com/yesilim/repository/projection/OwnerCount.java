package com.yesilim.repository.projection;

/** Kullanıcı başına sayım (ör. bitki sayısı). */
public record OwnerCount(Long ownerId, Long count) {
}
