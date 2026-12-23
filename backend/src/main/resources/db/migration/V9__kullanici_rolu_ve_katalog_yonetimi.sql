-- V9: Kullanıcı rolü ve yöneticinin düzenleyebildiği katalog
-- Her kullanıcı varsayılan olarak USER'dır. ADMIN; kataloğu yönetir, kullanıcı listesini ve genel istatistikleri görür.
-- İlk yönetici, YESILIM_ADMIN_EMAILS ortam değişkeninde adı geçen hesaptır (uygulama açılışta yükseltir).

ALTER TABLE app_user ADD COLUMN role VARCHAR(10) DEFAULT 'USER' NOT NULL;
ALTER TABLE app_user ADD CONSTRAINT chk_user_role CHECK (role IN ('USER', 'ADMIN'));

COMMENT ON COLUMN app_user.role IS 'USER: standart kullanıcı, ADMIN: yönetici';

-- Katalogdaki 32 tür elle numaralandırılmıştı (1–32); yöneticinin eklediği türler 1000'den başlar.
CREATE SEQUENCE plant_species_seq START WITH 1000 INCREMENT BY 1;

COMMENT ON TABLE plant_species IS 'Bitki kataloğu: türlerin önerilen bakım profilleri (yöneticiler düzenler)';
