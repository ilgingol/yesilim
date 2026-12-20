-- V3: Kullanıcı konumu
-- Hava tahmini her kullanıcının seçtiği şehre göre alınır. Mevcut kullanıcılar varsayılan olarak İstanbul'dadır.

ALTER TABLE app_user ADD COLUMN city_name VARCHAR(100)     NOT NULL DEFAULT 'İstanbul';
ALTER TABLE app_user ADD COLUMN latitude  DOUBLE PRECISION NOT NULL DEFAULT 41.01;
ALTER TABLE app_user ADD COLUMN longitude DOUBLE PRECISION NOT NULL DEFAULT 28.98;

ALTER TABLE app_user ADD CONSTRAINT chk_app_user_city_not_blank CHECK (TRIM(city_name) <> '');
ALTER TABLE app_user ADD CONSTRAINT chk_app_user_latitude  CHECK (latitude  BETWEEN -90  AND 90);
ALTER TABLE app_user ADD CONSTRAINT chk_app_user_longitude CHECK (longitude BETWEEN -180 AND 180);

COMMENT ON COLUMN app_user.city_name IS 'Hava durumu için seçilen şehir';
COMMENT ON COLUMN app_user.latitude  IS 'Şehrin enlemi (WGS84)';
COMMENT ON COLUMN app_user.longitude IS 'Şehrin boylamı (WGS84)';
