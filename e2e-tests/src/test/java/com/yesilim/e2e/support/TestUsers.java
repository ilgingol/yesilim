package com.yesilim.e2e.support;

import java.util.UUID;

/** Test kullanıcıları. Her test kendi kullanıcısını oluşturur; testler veritabanındaki önceki verilere bağlı değildir. */
public final class TestUsers {

    /** Yalnızca E2E testlerinde kullanılan şifre (gerçek bir hesaba ait değildir). */
    public static final String PASSWORD = "E2e-test-sifresi-2026";

    private TestUsers() {
    }

    /** Her çağrıda yeni, benzersiz bir e-posta adresi. */
    public static String uniqueEmail(String prefix) {
        return "e2e-" + prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@ornek.com";
    }
}
