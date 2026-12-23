-- V10: Bahçıvan rolü
-- Bitki kataloğu (türler, bakım aralıkları, ipuçları) bitkiden anlayan biri tarafından düzenlenmeli; yöneticinin
-- işi kullanıcıları ve rolleri yönetmektir. Bu nedenle katalog düzenleme yetkisi ayrı bir role verildi.
-- Bahçıvanı yönetici atar.

ALTER TABLE app_user DROP CONSTRAINT chk_user_role;
ALTER TABLE app_user ADD CONSTRAINT chk_user_role CHECK (role IN ('USER', 'GARDENER', 'ADMIN'));

COMMENT ON COLUMN app_user.role IS 'USER: standart kullanıcı, GARDENER: bahçıvan (kataloğu düzenler), ADMIN: yönetici';
COMMENT ON TABLE plant_species IS 'Bitki kataloğu: türlerin önerilen bakım profilleri (bahçıvanlar düzenler)';
