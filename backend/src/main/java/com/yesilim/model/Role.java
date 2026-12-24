package com.yesilim.model;

/**
 * Kullanıcı rolü. Her hesabın tek rolü vardır; görevler ayrıdır (bahçıvan kullanıcıları yönetemez, yönetici
 * kataloğu düzenleyemez). Şema: V9 ve V10 migration'ları.
 */
public enum Role {
    /** Standart kullanıcı: yalnızca kendi bitkilerini yönetir. */
    USER,
    /** Bahçıvan: ayrıca bitki kataloğunu (türler, bakım aralıkları, ipuçları) düzenler. */
    GARDENER,
    /** Yönetici: ayrıca kullanıcıları ve rollerini yönetir, uygulama geneli istatistikleri görür. */
    ADMIN
}
