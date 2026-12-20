package com.yesilim.web;

import com.yesilim.user.EmailAlreadyUsedException;
import com.yesilim.user.RegisterRequest;
import com.yesilim.user.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/** Giriş ve kayıt sayfaları. Giriş formunu Spring Security işler (POST /login). */
@Controller
public class AuthWebController {

    private final UserService userService;

    public AuthWebController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterRequest());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterRequest form, BindingResult errors) {
        if (errors.hasErrors()) {
            return "register";
        }
        try {
            userService.register(form);
        } catch (EmailAlreadyUsedException e) {
            errors.rejectValue("email", "duplicate", "Bu e-posta adresi zaten kayıtlı");
            return "register";
        }
        return "redirect:/login?registered";
    }
}
