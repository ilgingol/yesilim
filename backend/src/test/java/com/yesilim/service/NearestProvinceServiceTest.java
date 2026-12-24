package com.yesilim.service;

import com.yesilim.client.CitySearchClient.City;
import com.yesilim.service.NearestProvinceService.Province;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class NearestProvinceServiceTest {

    private final NearestProvinceService nearest = new NearestProvinceService();

    @Test
    @DisplayName("81 il var, adlar benzersiz ve hepsi Türkiye sınırları içinde")
    void listContainsAll81ProvincesInsideTurkey() {
        assertThat(NearestProvinceService.PROVINCES).hasSize(81);
        assertThat(NearestProvinceService.PROVINCES).extracting(Province::name).doesNotHaveDuplicates();
        assertThat(NearestProvinceService.PROVINCES).allSatisfy(p -> {
            assertThat(p.latitude()).isBetween(35.8, 42.2);
            assertThat(p.longitude()).isBetween(25.6, 44.9);
        });
    }

    @Test
    @DisplayName("Her il merkezi kendi iline bağlanır (iki ilin koordinatı karışmamış)")
    void everyCentreMapsToItself() {
        assertThat(NearestProvinceService.PROVINCES).allSatisfy(p ->
                assertThat(nearest.find(p.latitude(), p.longitude())).get().extracting(City::name).isEqualTo(p.name()));
    }

    @ParameterizedTest(name = "{0}, {1} → {2}")
    @CsvSource({
            "40.99, 29.03, İstanbul",   // Kadıköy
            "39.92, 32.85, Ankara",     // Kızılay
            "36.55, 32.00, Antalya",    // Alanya
            "38.32, 26.30, İzmir",      // Çeşme
    })
    @DisplayName("İlçedeki konum bağlı olduğu ile bağlanır")
    void districtMapsToItsProvince(double latitude, double longitude, String province) {
        assertThat(nearest.find(latitude, longitude)).get().extracting(City::name).isEqualTo(province);
    }

    @Test
    @DisplayName("Dönen koordinat il merkezi değil kullanıcının konumudur, ~1 km'ye yuvarlanır")
    void returnsUsersOwnRoundedCoordinates() {
        City city = nearest.find(40.98765, 29.03456).orElseThrow();

        assertThat(city.latitude()).isEqualTo(40.99);
        assertThat(city.longitude()).isEqualTo(29.03);
        assertThat(city.country()).isEqualTo("Türkiye");
    }

    @Test
    @DisplayName("Yurt dışındaki konum hiçbir ile bağlanmaz")
    void farAwayLocationHasNoProvince() {
        assertThat(nearest.find(37.98, 23.73)).isEmpty();   // Atina
        assertThat(nearest.find(51.51, -0.13)).isEmpty();   // Londra
    }

    @Test
    @DisplayName("Uzaklık hesabı: Ankara–İstanbul yaklaşık 350 km")
    void distanceIsGreatCircle() {
        assertThat(NearestProvinceService.distanceKm(39.93, 32.86, 41.01, 28.98)).isCloseTo(350, within(5.0));
        assertThat(NearestProvinceService.distanceKm(39.93, 32.86, 39.93, 32.86)).isZero();
    }
}
