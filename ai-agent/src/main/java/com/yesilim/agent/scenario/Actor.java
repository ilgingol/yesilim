package com.yesilim.agent.scenario;

/** Bir adımı kimin gönderdiği. Her senaryo için {@code USER} ve {@code OTHER} yeniden oluşturulur. */
public enum Actor {
    /** Senaryonun ana kullanıcısı; bir bitkisi var. */
    USER,
    /** Başka bir kullanıcı; onun da bir bitkisi var. Ana kullanıcı onun verisini görmemeli. */
    OTHER,
    GARDENER,
    ADMIN,
    /** Giriş yapmamış ziyaretçi (token yok). */
    ANONYMOUS
}
