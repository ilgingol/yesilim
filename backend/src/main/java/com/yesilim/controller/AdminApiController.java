package com.yesilim.controller;

import com.yesilim.dto.request.RoleRequest;
import com.yesilim.dto.response.UserResponse;
import com.yesilim.security.CurrentUser;
import com.yesilim.service.AdminService;
import com.yesilim.service.AdminService.AdminUser;
import com.yesilim.service.AdminService.Overview;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Yönetici uçları: kullanıcılar, roller ve genel özet. Erişim SecurityConfig'te denetlenir (yönetici değilse 403). */
@RestController
@RequestMapping("/api/admin")
public class AdminApiController {

    private final AdminService adminService;

    public AdminApiController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    public Overview overview() {
        return adminService.overview();
    }

    @GetMapping("/users")
    public List<AdminUser> users() {
        return adminService.users();
    }

    @PutMapping("/users/{userId}/role")
    public UserResponse changeRole(Authentication auth, @PathVariable long userId, @RequestBody RoleRequest request) {
        return UserResponse.of(adminService.changeRole(CurrentUser.id(auth), userId, request.role()));
    }
}
