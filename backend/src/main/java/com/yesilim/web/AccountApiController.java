package com.yesilim.web;

import com.yesilim.catalog.InvalidFieldException;
import com.yesilim.model.DailyWeather;
import com.yesilim.security.AuthService;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.PlantService;
import com.yesilim.user.LocationRequest;
import com.yesilim.user.NameChangeRequest;
import com.yesilim.user.PasswordChangeRequest;
import com.yesilim.user.UserService;
import com.yesilim.weather.CitySearchService;
import com.yesilim.weather.CitySearchService.City;
import com.yesilim.weather.NearestProvince;
import com.yesilim.web.dto.AuthDtos.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Hesap: ad ve şifre değiştirme (her rol), konum, şehir arama ve konuma göre hava tahmini (yalnızca Kullanıcı rolü).
 * Hangi ucun hangi role açık olduğu SecurityConfig'te tanımlıdır.
 */
@RestController
public class AccountApiController {

    static final int MIN_QUERY_LENGTH = 2;
    static final int MAX_QUERY_LENGTH = 100;

    private final UserService userService;
    private final CitySearchService citySearchService;
    private final PlantService plantService;
    private final NearestProvince nearestProvince;
    private final AuthService authService;

    public AccountApiController(UserService userService, CitySearchService citySearchService, PlantService plantService,
                                NearestProvince nearestProvince, AuthService authService) {
        this.nearestProvince = nearestProvince;
        this.authService = authService;
        this.userService = userService;
        this.citySearchService = citySearchService;
        this.plantService = plantService;
    }

    /** Şehir arar. Çok kısa veya çok uzun aramalar dış servise gönderilmeden boş sonuç döner. */
    @GetMapping("/api/cities")
    public List<City> searchCities(@RequestParam(name = "query", defaultValue = "") String query) {
        String q = query.trim();
        if (q.length() < MIN_QUERY_LENGTH || q.length() > MAX_QUERY_LENGTH) {
            return List.of();
        }
        return citySearchService.search(q);
    }

    /** Tarayıcının bulduğu konuma en yakın il ("Konumumu bul"). Yakında il yoksa (ör. yurt dışı) 404. */
    @GetMapping("/api/cities/nearest")
    public City nearestCity(@RequestParam("latitude") double latitude, @RequestParam("longitude") double longitude) {
        if (latitude < -90 || latitude > 90) {
            throw new InvalidFieldException("latitude", "Enlem -90 ile 90 arasında olmalı");
        }
        if (longitude < -180 || longitude > 180) {
            throw new InvalidFieldException("longitude", "Boylam -180 ile 180 arasında olmalı");
        }
        return nearestProvince.find(latitude, longitude)
                .orElseThrow(() -> new NoSuchElementException(
                        "Bu konumun yakınında bilinen bir il yok; şehrinizi arayarak seçin"));
    }

    @PutMapping("/api/me/name")
    public UserResponse changeName(Authentication auth, @Valid @RequestBody NameChangeRequest request) {
        return UserResponse.of(userService.changeDisplayName(CurrentUser.id(auth), request.displayName()));
    }

    /** Başarılıysa gövdesiz 204 döner. Açık oturumlar (token) süreleri dolana kadar geçerli kalır. */
    @PutMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(Authentication auth, @Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(CurrentUser.id(auth), request.currentPassword(), request.newPassword());
    }

    @PutMapping("/api/me/location")
    public UserResponse changeLocation(Authentication auth, @Valid @RequestBody LocationRequest request) {
        return UserResponse.of(userService.changeLocation(CurrentUser.id(auth), request.toLocation()));
    }

    @GetMapping("/api/me/forecast")
    public List<DailyWeather> forecast(Authentication auth) {
        return plantService.forecast(CurrentUser.id(auth));
    }
}
