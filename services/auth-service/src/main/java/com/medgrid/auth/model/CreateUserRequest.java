package com.medgrid.auth.model;

import com.medgrid.auth.model.Role;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;

public record CreateUserRequest(
    @NotBlank String username,
    @NotBlank @Email String email,
    @NotBlank String password,
    @NotBlank String fullName,
    Set<Role> roles,
    Role role) {
  public CreateUserRequest(
      String username, String email, String password, String fullName, Set<Role> roles) {
    this(username, email, password, fullName, roles, null);
  }

  @AssertTrue(message = "At least one role must be selected")
  public boolean isRoleSelectionValid() {
    return role != null || (roles != null && !roles.isEmpty());
  }

  public Set<Role> resolvedRoles() {
    if (roles != null && !roles.isEmpty()) {
      return Set.copyOf(roles);
    }
    return role == null ? Set.of() : Set.of(role);
  }
}
