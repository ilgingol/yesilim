package com.yesilim.service;

import com.yesilim.client.CitySearchClient.City;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Tarayıcının verdiği koordinata en yakın il merkezini bulur ("Konumumu bul").
 * Dış servis kullanılmaz: Open-Meteo koordinattan şehir adı vermez, OpenStreetMap gibi servisler ise kullanıcının konumunu
 * üçüncü tarafa gönderir. 81 il merkezi uygulamanın içindedir; sonuç her zaman aynıdır ve test edilebilir.
 */
@Component
public class NearestProvinceService {

    /** Bu mesafeden uzaktaki konum (ör. yurt dışı) bir ile bağlanmaz. En büyük il (Konya) merkezden ~150 km uzanır. */
    static final double MAX_DISTANCE_KM = 150;
    private static final double EARTH_RADIUS_KM = 6371;

    record Province(String name, double latitude, double longitude) { }

    static final List<Province> PROVINCES = List.of(
            new Province("Adana", 37.00, 35.32), new Province("Adıyaman", 37.76, 38.28),
            new Province("Afyonkarahisar", 38.76, 30.54), new Province("Ağrı", 39.72, 43.05),
            new Province("Aksaray", 38.37, 34.03), new Province("Amasya", 40.65, 35.83),
            new Province("Ankara", 39.93, 32.86), new Province("Antalya", 36.89, 30.71),
            new Province("Ardahan", 41.11, 42.70), new Province("Artvin", 41.18, 41.82),
            new Province("Aydın", 37.85, 27.85), new Province("Balıkesir", 39.65, 27.88),
            new Province("Bartın", 41.63, 32.34), new Province("Batman", 37.89, 41.13),
            new Province("Bayburt", 40.26, 40.23), new Province("Bilecik", 40.14, 29.98),
            new Province("Bingöl", 38.88, 40.50), new Province("Bitlis", 38.40, 42.11),
            new Province("Bolu", 40.74, 31.61), new Province("Burdur", 37.72, 30.29),
            new Province("Bursa", 40.19, 29.06), new Province("Çanakkale", 40.15, 26.41),
            new Province("Çankırı", 40.60, 33.62), new Province("Çorum", 40.55, 34.95),
            new Province("Denizli", 37.78, 29.09), new Province("Diyarbakır", 37.91, 40.24),
            new Province("Düzce", 40.84, 31.16), new Province("Edirne", 41.68, 26.56),
            new Province("Elazığ", 38.68, 39.22), new Province("Erzincan", 39.75, 39.49),
            new Province("Erzurum", 39.90, 41.27), new Province("Eskişehir", 39.78, 30.52),
            new Province("Gaziantep", 37.07, 37.38), new Province("Giresun", 40.91, 38.39),
            new Province("Gümüşhane", 40.46, 39.48), new Province("Hakkari", 37.58, 43.74),
            new Province("Hatay", 36.20, 36.16), new Province("Iğdır", 39.92, 44.04),
            new Province("Isparta", 37.76, 30.55), new Province("İstanbul", 41.01, 28.98),
            new Province("İzmir", 38.42, 27.14), new Province("Kahramanmaraş", 37.58, 36.94),
            new Province("Karabük", 41.20, 32.62), new Province("Karaman", 37.18, 33.22),
            new Province("Kars", 40.60, 43.10), new Province("Kastamonu", 41.38, 33.78),
            new Province("Kayseri", 38.72, 35.49), new Province("Kilis", 36.72, 37.12),
            new Province("Kırıkkale", 39.85, 33.51), new Province("Kırklareli", 41.74, 27.22),
            new Province("Kırşehir", 39.15, 34.17), new Province("Kocaeli", 40.77, 29.92),
            new Province("Konya", 37.87, 32.48), new Province("Kütahya", 39.42, 29.98),
            new Province("Malatya", 38.35, 38.31), new Province("Manisa", 38.61, 27.43),
            new Province("Mardin", 37.31, 40.74), new Province("Mersin", 36.81, 34.64),
            new Province("Muğla", 37.22, 28.36), new Province("Muş", 38.75, 41.51),
            new Province("Nevşehir", 38.62, 34.71), new Province("Niğde", 37.97, 34.68),
            new Province("Ordu", 40.98, 37.88), new Province("Osmaniye", 37.07, 36.25),
            new Province("Rize", 41.02, 40.52), new Province("Sakarya", 40.78, 30.40),
            new Province("Samsun", 41.29, 36.33), new Province("Siirt", 37.93, 41.94),
            new Province("Sinop", 42.03, 35.15), new Province("Sivas", 39.75, 37.02),
            new Province("Şanlıurfa", 37.16, 38.79), new Province("Şırnak", 37.52, 42.46),
            new Province("Tekirdağ", 40.98, 27.51), new Province("Tokat", 40.31, 36.55),
            new Province("Trabzon", 41.00, 39.72), new Province("Tunceli", 39.11, 39.55),
            new Province("Uşak", 38.68, 29.41), new Province("Van", 38.49, 43.38),
            new Province("Yalova", 40.65, 29.27), new Province("Yozgat", 39.82, 34.81),
            new Province("Zonguldak", 41.45, 31.79));

    /**
     * Koordinata en yakın ili döner. Dönen şehrin koordinatı il merkezi değil kullanıcının kendi konumudur (iki basamağa,
     * yaklaşık 1 km'ye yuvarlanmış): hava tahmini bulunduğu yer için alınır, ad yalnızca gösterim içindir.
     */
    public Optional<City> find(double latitude, double longitude) {
        return PROVINCES.stream()
                .min(Comparator.comparingDouble(p -> distanceKm(latitude, longitude, p.latitude(), p.longitude())))
                .filter(p -> distanceKm(latitude, longitude, p.latitude(), p.longitude()) <= MAX_DISTANCE_KM)
                .map(p -> new City(p.name(), null, "Türkiye", round(latitude), round(longitude)));
    }

    /** İki nokta arasındaki büyük çember uzaklığı (haversine). */
    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
