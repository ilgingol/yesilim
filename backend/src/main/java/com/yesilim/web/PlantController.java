package com.yesilim.web;

import com.yesilim.model.Plant;
import com.yesilim.service.PlantService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.time.LocalDate;

/** Web arayüzü (Thymeleaf sayfaları). */
@Controller
public class PlantController {

    private final PlantService service;

    public PlantController(PlantService service) {
        this.service = service;
    }

    @GetMapping("/")
    public String list(Model model) {
        model.addAttribute("plants", service.listWithPlans());
        return "plants";
    }

    @GetMapping("/plants/new")
    public String newForm(Model model) {
        Plant plant = new Plant();
        plant.setWateringIntervalDays(3);
        plant.setLastWatered(LocalDate.now());
        model.addAttribute("plant", plant);
        return "plant-form";
    }

    @GetMapping("/plants/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("plant", service.get(id));
        return "plant-form";
    }

    @PostMapping("/plants")
    public String save(@Valid @ModelAttribute("plant") Plant plant, BindingResult errors) {
        if (errors.hasErrors()) {
            return "plant-form";
        }
        service.save(plant);
        return "redirect:/";
    }

    @PostMapping("/plants/{id}/water")
    public String water(@PathVariable Long id) {
        service.markWatered(id);
        return "redirect:/";
    }

    @PostMapping("/plants/{id}/delete")
    public String delete(@PathVariable Long id) {
        service.delete(id);
        return "redirect:/";
    }
}
