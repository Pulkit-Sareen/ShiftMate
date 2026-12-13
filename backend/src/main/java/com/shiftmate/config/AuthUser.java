package com.shiftmate.config;

import com.shiftmate.domain.Role;

/** The logged-in user, available in controllers via @AuthenticationPrincipal. */
public record AuthUser(Long id, String email, Role role) {
}
