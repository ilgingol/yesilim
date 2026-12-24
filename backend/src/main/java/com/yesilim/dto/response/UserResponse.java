package com.yesilim.dto.response;

import com.yesilim.model.AppUser;
import com.yesilim.model.Location;
import com.yesilim.model.Role;

/** Kullanıcı bilgisi; şifre özeti hiçbir yanıtta yer almaz. */
public record UserResponse(Long id, String email, String displayName, Location location, Role role,
                           boolean locationChosen) {

    public static UserResponse of(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getLocation(), user.getRole(),
                user.isLocationChosen());
    }
}
