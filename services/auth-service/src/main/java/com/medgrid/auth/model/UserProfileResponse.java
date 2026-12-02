package com.medgrid.auth.model;

import java.util.Set;
import java.util.UUID;

public record UserProfileResponse(
    UUID id, String username, String email, String fullName, Set<String> roles, boolean active) {}
