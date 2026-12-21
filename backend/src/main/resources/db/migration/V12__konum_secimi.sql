-- Kullanıcı şehrini kendisi seçti mi? Seçmeyenler varsayılan İstanbul'dadır ve arayüz onlara şehir seçmelerini hatırlatır.
ALTER TABLE app_user ADD COLUMN location_chosen BOOLEAN NOT NULL DEFAULT FALSE;

-- Şehri varsayılandan farklı olan mevcut kullanıcılar zaten seçim yapmıştır.
UPDATE app_user SET location_chosen = TRUE WHERE city_name <> 'İstanbul';
