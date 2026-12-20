package com.yesilim.web;

import com.yesilim.security.AuthService;
import com.yesilim.security.CurrentUser;
import com.yesilim.security.TokenService;
import com.yesilim.user.RegisterRequest;
import com.yesilim.user.UserService;
import com.yesilim.web.dto.AuthDtos.LoginRequest;
import com.yesilim.web.dto.AuthDtos.TokenResponse;
import com.yesilim.web.dto.AuthDtos.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.NoSuchElementException;

/** Kayıt, giriş ve oturumdaki kullanıcı bilgisi. */
@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private final UserService userService;
    private final AuthService authService;

    public AuthApiController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.of(userService.register(request));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        TokenService.IssuedToken token = authService.login(request.email(), request.password());
        return TokenResponse.bearer(token.value(), token.expiresAt());
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return userService.findById(CurrentUser.id(authentication))
                .map(UserResponse::of)
                .orElseThrow(() -> new NoSuchElementException("Kullanıcı bulunamadı"));
    }
}
