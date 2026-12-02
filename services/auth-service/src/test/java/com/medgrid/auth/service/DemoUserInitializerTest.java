package com.medgrid.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class DemoUserInitializerTest {
  @Mock private UserRepository userRepository;

  @Test
  void seedsOnlyAdminAndSkipsExistingAdmin() {
    BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    when(userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase("admin", "admin@medgrid.local"))
        .thenReturn(Optional.empty())
        .thenReturn(
            Optional.of(
                new UserEntity(
                    UUID.randomUUID(),
                    "admin",
                    "admin@medgrid.local",
                    "existing-hash",
                    "Administrateur MedGrid",
                    true,
                    Instant.now(),
                    Set.of(Role.ADMIN))));
    DemoUserInitializer initializer =
        new DemoUserInitializer(userRepository, passwordEncoder, "demo-password");

    initializer.run();
    initializer.run();

    ArgumentCaptor<UserEntity> savedUser = ArgumentCaptor.forClass(UserEntity.class);
    verify(userRepository).save(savedUser.capture());
    assertEquals("admin", savedUser.getValue().getUsername());
    assertEquals("admin@medgrid.local", savedUser.getValue().getEmail());
    assertEquals(Set.of(Role.ADMIN), savedUser.getValue().getRoles());
    assertTrue(passwordEncoder.matches("demo-password", savedUser.getValue().getPasswordHash()));
    verify(userRepository, times(2)).count();
  }
}
