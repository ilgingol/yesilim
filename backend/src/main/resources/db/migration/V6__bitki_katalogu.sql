-- V6: Bitki kataloğu
-- Sık yetiştirilen türlerin bakım profilleri. Kullanıcı bitki eklerken katalogdan seçerse sulama ve gübreleme
-- aralıkları otomatik doldurulur. Değerler ev koşulları için genel başlangıç noktalarıdır; kullanıcı değiştirebilir.
-- Evcil hayvan zehirliliği bilgisi ASPCA'nın zehirli/zehirsiz bitki listesine dayanır.

CREATE TABLE plant_species (
    id                        BIGINT       PRIMARY KEY,
    slug                      VARCHAR(50)  NOT NULL,
    common_name               VARCHAR(100) NOT NULL,
    scientific_name           VARCHAR(150) NOT NULL,
    category                  VARCHAR(20)  NOT NULL,
    watering_interval_days    INTEGER      NOT NULL,
    fertilizing_interval_days INTEGER,
    light                     VARCHAR(10)  NOT NULL,
    difficulty                VARCHAR(10)  NOT NULL,
    toxic_to_pets             BOOLEAN      NOT NULL,
    outdoor_friendly          BOOLEAN      NOT NULL,
    care_tip                  VARCHAR(300) NOT NULL,

    CONSTRAINT uq_plant_species_slug UNIQUE (slug),
    CONSTRAINT chk_species_category CHECK (category IN
        ('HERB', 'VEGETABLE', 'SUCCULENT', 'CACTUS', 'FOLIAGE', 'FLOWERING', 'FERN', 'HANGING', 'TREE')),
    CONSTRAINT chk_species_watering CHECK (watering_interval_days BETWEEN 1 AND 60),
    CONSTRAINT chk_species_fertilizing CHECK (fertilizing_interval_days IS NULL OR fertilizing_interval_days BETWEEN 7 AND 180),
    CONSTRAINT chk_species_light CHECK (light IN ('LOW', 'MEDIUM', 'BRIGHT', 'DIRECT')),
    CONSTRAINT chk_species_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD'))
);

COMMENT ON TABLE plant_species IS 'Bitki kataloğu: türlerin önerilen bakım profilleri (salt okunur referans verisi)';
COMMENT ON COLUMN plant_species.light IS 'LOW: az ışık, MEDIUM: orta/dolaylı, BRIGHT: bol dolaylı ışık, DIRECT: doğrudan güneş';

INSERT INTO plant_species (id, slug, common_name, scientific_name, category, watering_interval_days, fertilizing_interval_days, light, difficulty, toxic_to_pets, outdoor_friendly, care_tip) VALUES
(1,  'feslegen',          'Fesleğen',            'Ocimum basilicum',          'HERB',      2,  21, 'DIRECT', 'EASY',   FALSE, TRUE,  'Çiçek tomurcuklarını koparın; yapraklar daha bol ve aromatik olur.'),
(2,  'nane',              'Nane',                'Mentha spicata',            'HERB',      2,  30, 'BRIGHT', 'EASY',   TRUE,  TRUE,  'Hızlı yayılır; ayrı bir saksıda yetiştirin, toprağı hep hafif nemli tutun.'),
(3,  'biberiye',          'Biberiye',            'Salvia rosmarinus',         'HERB',      7,  60, 'DIRECT', 'EASY',   FALSE, TRUE,  'Fazla sudan hoşlanmaz; toprak tamamen kuruyunca sulayın.'),
(4,  'maydanoz',          'Maydanoz',            'Petroselinum crispum',      'HERB',      3,  30, 'BRIGHT', 'EASY',   TRUE,  TRUE,  'Dış yapraklardan başlayarak hasat edin, ortadaki filizler büyümeye devam etsin.'),
(5,  'lavanta',           'Lavanta',             'Lavandula angustifolia',    'FLOWERING', 10, 60, 'DIRECT', 'MEDIUM', TRUE,  TRUE,  'İyi drene olan, kumlu toprak sever; çiçeklenmeden sonra hafifçe budayın.'),
(6,  'domates',           'Domates',             'Solanum lycopersicum',      'VEGETABLE', 2,  14, 'DIRECT', 'MEDIUM', TRUE,  TRUE,  'Düzenli ve derin sulayın; yaprakları değil toprağı ıslatın.'),
(7,  'cilek',             'Çilek',               'Fragaria × ananassa',       'VEGETABLE', 2,  14, 'DIRECT', 'MEDIUM', FALSE, TRUE,  'Meyveler toprağa değmesin; altına saman veya malç serin.'),
(8,  'monstera',          'Deve tabanı',         'Monstera deliciosa',        'FOLIAGE',   7,  30, 'BRIGHT', 'EASY',   TRUE,  FALSE, 'Yapraklarını nemli bezle silin; tırmanması için yosun çubuğu verin.'),
(9,  'salon-sarmasigi',   'Salon sarmaşığı',     'Epipremnum aureum',         'HANGING',   7,  30, 'MEDIUM', 'EASY',   TRUE,  FALSE, 'Yapraklar sarkıyorsa susamıştır; sulayınca birkaç saatte toparlanır.'),
(10, 'pasa-kilici',       'Paşa kılıcı',         'Dracaena trifasciata',      'SUCCULENT', 14, 60, 'LOW',    'EASY',   TRUE,  FALSE, 'En sık yapılan hata fazla sulamaktır; kışın ayda bir su yeter.'),
(11, 'zamia',             'Zamia',               'Zamioculcas zamiifolia',    'FOLIAGE',   14, 60, 'LOW',    'EASY',   TRUE,  FALSE, 'Kökleri su depolar; toprak tamamen kurumadan sulamayın.'),
(12, 'baris-cicegi',      'Barış çiçeği',        'Spathiphyllum wallisii',    'FLOWERING', 5,  30, 'LOW',    'EASY',   TRUE,  FALSE, 'Susadığında yapraklarını belirgin şekilde düşürür; sulayınca hemen dikleşir.'),
(13, 'kaucuk',            'Kauçuk',              'Ficus elastica',            'TREE',      7,  30, 'BRIGHT', 'EASY',   TRUE,  FALSE, 'Yerini sık değiştirmeyin; ani değişimde yaprak dökebilir.'),
(14, 'keman-yaprakli-incir','Keman yapraklı incir','Ficus lyrata',            'TREE',      7,  30, 'BRIGHT', 'HARD',   TRUE,  FALSE, 'Hava akımından ve yer değişikliğinden hoşlanmaz; parlak bir köşede sabit tutun.'),
(15, 'aloe-vera',         'Aloe vera',           'Aloe vera',                 'SUCCULENT', 14, 90, 'DIRECT', 'EASY',   TRUE,  TRUE,  'Kaktüs toprağında yetiştirin; saksının dibinde su birikmemeli.'),
(16, 'kaktus',            'Kaktüs',              'Cactaceae',                 'CACTUS',    21, 90, 'DIRECT', 'EASY',   FALSE, TRUE,  'Kışın dinlenir; bu dönemde neredeyse hiç sulamayın.'),
(17, 'yesim',             'Para ağacı',          'Crassula ovata',            'SUCCULENT', 14, 90, 'BRIGHT', 'EASY',   TRUE,  FALSE, 'Bol ışıkta yaprak kenarları kırmızımsı olur; bu sağlıklı olduğunun işaretidir.'),
(18, 'orkide',            'Orkide',              'Phalaenopsis',              'FLOWERING', 7,  30, 'BRIGHT', 'MEDIUM', FALSE, FALSE, 'Kökler gümüşi griye dönünce sulayın; saksıyı 10 dakika suya daldırıp süzdürün.'),
(19, 'ataturk-cicegi',    'Atatürk çiçeği',      'Euphorbia pulcherrima',     'FLOWERING', 7,  30, 'BRIGHT', 'MEDIUM', TRUE,  FALSE, 'Soğuk camdan ve kaloriferden uzak tutun; 15 °C altında yaprak döker.'),
(20, 'sardunya',          'Sardunya',            'Pelargonium',               'FLOWERING', 4,  21, 'DIRECT', 'EASY',   TRUE,  TRUE,  'Solan çiçekleri koparın; yeni çiçeklenmeyi teşvik eder.'),
(21, 'begonya',           'Begonya',             'Begonia',                   'FLOWERING', 5,  21, 'MEDIUM', 'MEDIUM', TRUE,  FALSE, 'Yapraklarına su değdirmeyin; mantar lekesi oluşabilir.'),
(22, 'afrika-menekesi',   'Afrika menekşesi',    'Saintpaulia ionantha',      'FLOWERING', 5,  30, 'MEDIUM', 'MEDIUM', FALSE, FALSE, 'Oda sıcaklığındaki suyla, alttan (tabağa) sulayın.'),
(23, 'kurdele-cicegi',    'Kurdele çiçeği',      'Chlorophytum comosum',      'HANGING',   5,  30, 'MEDIUM', 'EASY',   FALSE, FALSE, 'Sarkan yavruları köklendirip yeni saksılara alabilirsiniz.'),
(24, 'egrelti',           'Boston eğrelti otu',  'Nephrolepis exaltata',      'FERN',      3,  30, 'MEDIUM', 'MEDIUM', FALSE, FALSE, 'Nemli ortam sever; banyo gibi ışık alan nemli bir yer idealdir.'),
(25, 'kalatea',           'Kalatea',             'Goeppertia orbifolia',      'FOLIAGE',   5,  30, 'MEDIUM', 'HARD',   FALSE, FALSE, 'Kireçli sudan hoşlanmaz; dinlendirilmiş veya filtrelenmiş su kullanın.'),
(26, 'areka-palmiyesi',   'Areka palmiyesi',     'Dypsis lutescens',          'TREE',      5,  30, 'BRIGHT', 'MEDIUM', FALSE, FALSE, 'Yaprak uçları kahverengileşirse hava kurudur; nemlendirme yapın.'),
(27, 'limon',             'Limon',               'Citrus limon',              'TREE',      5,  30, 'DIRECT', 'MEDIUM', TRUE,  TRUE,  'Kışı aydınlık ve serin bir yerde geçirsin; dondan mutlaka koruyun.'),
(28, 'zeytin',            'Zeytin',              'Olea europaea',             'TREE',      10, 60, 'DIRECT', 'EASY',   FALSE, TRUE,  'Kuraklığa dayanıklıdır; fazla sulama köklere zarar verir.'),
(29, 'gul',               'Gül',                 'Rosa',                      'FLOWERING', 3,  30, 'DIRECT', 'MEDIUM', FALSE, TRUE,  'Sabah saatlerinde, dibinden sulayın; yaprakları ıslatmak hastalığı artırır.'),
(30, 'ortanca',           'Ortanca',             'Hydrangea macrophylla',     'FLOWERING', 3,  30, 'MEDIUM', 'MEDIUM', TRUE,  TRUE,  'Bol su ister; sıcak günlerde öğleden sonra gölgede kalmalı.'),
(31, 'ekeverya',          'Ekeverya',            'Echeveria',                 'SUCCULENT', 10, 90, 'BRIGHT', 'EASY',   FALSE, TRUE,  'Yapraklarının arasına su kaçırmayın; toprağı sulayın.'),
(32, 'difenbahya',        'Difenbahya',          'Dieffenbachia seguine',     'FOLIAGE',   5,  30, 'MEDIUM', 'EASY',   TRUE,  FALSE, 'Özsuyu tahriş edicidir; budarken eldiven kullanın.');
