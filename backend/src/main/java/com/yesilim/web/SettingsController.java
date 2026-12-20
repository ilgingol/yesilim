package com.yesilim.web;

import com.yesilim.security.CurrentUser;
import com.yesilim.user.LocationRequest;
import com.yesilim.user.UserService;
import com.yesilim.weather.CitySearchService;
import com.yesilim.weather.ExternalServiceException;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Ayarlar sayfası: hava durumu için şehir arama ve seçme. */
@Controller
public class SettingsController {

    private final UserService userService;
    private final CitySearchService citySearchService;

    public SettingsController(UserService userService, CitySearchService citySearchService) {
        this.userService = userService;
        this.citySearchService = citySearchService;
    }

    @GetMapping("/settings")
    public String settings(@RequestParam(name = "query", required = false) String query, Model model) {
        model.addAttribute("query", query);
        if (query != null) {
            String q = query.trim();
            if (q.length() < AccountApiController.MIN_QUERY_LENGTH || q.length() > AccountApiController.MAX_QUERY_LENGTH) {
                model.addAttribute("searchError", "Lütfen en az " + AccountApiController.MIN_QUERY_LENGTH + " harf yazın");
            } else {
                try {
                    model.addAttribute("cities", citySearchService.search(q));
                } catch (ExternalServiceException e) {
                    model.addAttribute("cities", List.of());
                    model.addAttribute("searchError", "Şehir arama servisi şu anda yanıt vermiyor, lütfen daha sonra tekrar deneyin");
                }
            }
        }
        return "settings";
    }

    @PostMapping("/settings/location")
    public String changeLocation(Authentication auth, @Valid @ModelAttribute LocationRequest request, BindingResult errors) {
        if (errors.hasErrors()) {
            return "redirect:/settings?invalid";
        }
        userService.changeLocation(CurrentUser.id(auth), request.toLocation());
        return "redirect:/settings?saved";
    }
}
