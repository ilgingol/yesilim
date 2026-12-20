-- V4: Gübreleme takvimi
-- Gübreleme isteğe bağlıdır: aralığı boş olan bitkiler için gübreleme takvimi hesaplanmaz.

ALTER TABLE plant ADD COLUMN fertilizing_interval_days INTEGER;
ALTER TABLE plant ADD COLUMN last_fertilized DATE;

ALTER TABLE plant ADD CONSTRAINT chk_plant_fertilizing_interval
    CHECK (fertilizing_interval_days IS NULL OR fertilizing_interval_days BETWEEN 7 AND 180);

COMMENT ON COLUMN plant.fertilizing_interval_days IS 'Kaç günde bir gübrelendiği; boşsa gübreleme takip edilmez';
COMMENT ON COLUMN plant.last_fertilized           IS 'Son gübreleme tarihi; boşsa henüz gübrelenmemiştir';
