package com.yesilim.agent.failure;

/**
 * JUnit raporunda kırılmış görünen bir test.
 *
 * @param ref       raporda ve LLM mesajında kullanılan kimlik (F01, F02 …)
 * @param stage     hangi aşamaya ait (raporun bulunduğu yerden çıkarılır)
 * @param className test sınıfı (paketsiz)
 * @param name      test adı
 * @param error     {@code true}: beklenmeyen istisna (error), {@code false}: doğrulama tutmadı (failure)
 * @param message   hata mesajı
 * @param detail    yığın izinin ilgili kısmı (projenin kendi satırları önce)
 */
public record FailedTest(String ref, String stage, String className, String name, boolean error, String message,
                         String detail) {

    public FailedTest withRef(String newRef) {
        return new FailedTest(newRef, stage, className, name, error, message, detail);
    }
}
