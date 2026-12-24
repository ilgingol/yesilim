package com.yesilim.dto.request;

import com.yesilim.model.Role;

/** Yöneticinin bir kullanıcıya verdiği yeni rol. */
public record RoleRequest(Role role) {
}
