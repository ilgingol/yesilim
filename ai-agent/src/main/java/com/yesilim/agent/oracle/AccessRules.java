package com.yesilim.agent.oracle;

import com.yesilim.agent.scenario.Actor;

import java.util.Set;

/**
 * Hangi rolün hangi uçlara erişebileceği; {@code docs/MIMARI.md} "REST API" ve "Roller" bölümlerinin kural olarak
 * yazılmış hâli. Ajan bu tabloyu LLM'den değil koddan alır: güvenlik kararı modelin yorumuna bırakılmaz.
 */
public final class AccessRules {

    private static final Set<String> PUBLIC = Set.of("/api/auth/register", "/api/auth/login");
    private static final Set<String> EVERY_ROLE = Set.of("/api/auth/me", "/api/me/name", "/api/me/password", "/api/species");

    private AccessRules() {
    }

    public static boolean isPublic(String path) {
        return PUBLIC.contains(pathOnly(path));
    }

    /** Aktör bu yola başarılı yanıt alabilir mi? */
    public static boolean allows(Actor actor, String path) {
        String p = pathOnly(path);
        if (PUBLIC.contains(p)) {
            return true;
        }
        if (actor == Actor.ANONYMOUS) {
            return false;
        }
        if (EVERY_ROLE.contains(p) || p.startsWith("/api/species/")) {
            return true;
        }
        if (p.startsWith("/api/admin/")) {
            return actor == Actor.ADMIN;
        }
        if (p.startsWith("/api/gardener/") || p.startsWith("/api/catalog/")) {
            return actor == Actor.GARDENER;
        }
        // İşaretsiz uçlar yalnızca Kullanıcı rolüne açıktır (bitkiler, bugün, takvim, sorular, konum …).
        return actor == Actor.USER || actor == Actor.OTHER;
    }

    static String pathOnly(String path) {
        int query = path.indexOf('?');
        String p = query < 0 ? path : path.substring(0, query);
        return p.length() > 1 && p.endsWith("/") ? p.substring(0, p.length() - 1) : p;
    }
}
