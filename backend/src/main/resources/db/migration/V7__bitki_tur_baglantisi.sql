-- V7: Bitkinin katalogdaki türe bağlanması (isteğe bağlı)
-- Katalogdan seçilmeyen bitkilerde boş kalır; kullanıcının yazdığı serbest tür adı (species) korunur.

ALTER TABLE plant ADD COLUMN species_id BIGINT;
ALTER TABLE plant ADD CONSTRAINT fk_plant_species FOREIGN KEY (species_id) REFERENCES plant_species (id);
CREATE INDEX idx_plant_species ON plant (species_id);

COMMENT ON COLUMN plant.species_id IS 'Katalogdaki tür (plant_species); boşsa kullanıcı türü kendisi girmiştir';
