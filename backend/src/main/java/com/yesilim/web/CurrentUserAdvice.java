package com.yesilim.web;

import com.yesilim.user.AppUserPrincipal;
import com.yesilim.user.UserService;
import com.yesilim.web.dto.AuthDtos.UserResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Oturum açmış kullanıcının güncel bilgilerini (ad, şehir) web sayfalarının üst bilgisi için modele ekler.
 * Bilgi her istekte veritabanından okunur; böylece şehir değişikliği hemen görünür.
 */
@ControllerAdvice(assignableTypes = {PlantController.class, SettingsController.class})
public class CurrentUserAdvice {

    private final UserService userService;

    public CurrentUserAdvice(UserService userService) {
        this.userService = userService;
    }

    @ModelAttribute("currentUser")
    public UserResponse currentUser(@AuthenticationPrincipal AppUserPrincipal principal) {
        if (principal == null) {
            return null;
        }
        return userService.findById(principal.getId()).map(UserResponse::of).orElse(null);
    }
}
