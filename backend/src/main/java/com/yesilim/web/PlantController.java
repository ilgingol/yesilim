package com.yesilim.web;

import com.yesilim.model.Plant;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.PlantService;
import com.yesilim.user.AppUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.time.Clock;
import java.time.LocalDate;

/** Web arayüzü (Thymeleaf). Oturum açmış kullanıcının bitkileriyle çalışır. */
@Controller
public class PlantController {

    private final PlantService service;
    private final Clock clock;

    public PlantController(PlantService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @ModelAttribute("currentUserName")
    public String currentUserName(@AuthenticationPrincipal AppUserPrincipal principal) {
        return principal == null ? null : principal.getDisplayName();
    }

    @GetMapping("/")
    public String list(Authentication auth, Model model) {
        model.addAttribute("plants", service.listWithPlans(CurrentUser.id(auth)));
        return "plants";
    }

    @GetMapping("/plants/new")
    public String newForm(Model model) {
        Plant plant = new Plant();
        plant.setWateringIntervalDays(3);
        plant.setLastWatered(LocalDate.now(clock));
        model.addAttribute("plant", plant);
        return "plant-form";
    }

    @GetMapping("/plants/{id}/edit")
    public String editForm(Authentication auth, @PathVariable Long id, Model model) {
        model.addAttribute("plant", service.get(CurrentUser.id(auth), id));
        return "plant-form";
    }

    @PostMapping("/plants")
    public String save(Authentication auth, @Valid @ModelAttribute("plant") Plant plant, BindingResult errors) {
        if (errors.hasErrors()) {
            return "plant-form";
        }
        long userId = CurrentUser.id(auth);
        if (plant.getId() == null) {
            service.create(userId, plant);
        } else {
            service.update(userId, plant.getId(), plant);
        }
        return "redirect:/";
    }

    @PostMapping("/plants/{id}/water")
    public String water(Authentication auth, @PathVariable Long id) {
        service.markWatered(CurrentUser.id(auth), id);
        return "redirect:/";
    }

    @PostMapping("/plants/{id}/delete")
    public String delete(Authentication auth, @PathVariable Long id) {
        service.delete(CurrentUser.id(auth), id);
        return "redirect:/";
    }
}
