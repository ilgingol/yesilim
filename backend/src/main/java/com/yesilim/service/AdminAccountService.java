package com.yesilim.service;

import com.yesilim.model.Role;
import com.yesilim.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * İlk yöneticilerin belirlenmesi. Yönetici e-postaları koda veya veritabanı betiğine değil, ortam değişkenine
 * ({@code YESILIM_ADMIN_EMAILS}, virgülle ayrılmış) yazılır. Bu adreslerle kayıt olan hesap doğrudan ADMIN olur;
 * zaten kayıtlıysa uygulama açılışta yükseltilir. Sonraki yöneticileri mevcut bir yönetici atayabilir.
 *
 * <p>Listeden çıkarılan bir adres otomatik olarak USER'a düşürülmez: rol değişikliği bilinçli bir yönetici işlemidir.</p>
 */
@Component
public class AdminAccountService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountService.class);

    private final Set<String> emails;
    private final UserRepository repository;

    public AdminAccountService(@Value("${yesilim.admin.emails:}") String emails, UserRepository repository) {
        this.emails = Arrays.stream(emails.split(","))
                .map(UserService::normalizeEmail)
                .filter(Objects::nonNull)
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.repository = repository;
    }

    /** Bu e-posta ile kayıt olan hesap yönetici mi olmalı? */
    public boolean isConfiguredAdmin(String email) {
        return emails.contains(UserService.normalizeEmail(email));
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String email : emails) {
            repository.findByEmail(email)
                    .filter(user -> !user.isAdmin())
                    .ifPresent(user -> {
                        user.changeRole(Role.ADMIN);
                        log.info("Kullanıcı #{} yapılandırma gereği yönetici yapıldı", user.getId());
                    });
        }
    }
}
