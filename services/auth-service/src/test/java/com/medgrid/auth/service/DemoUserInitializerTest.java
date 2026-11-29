package com.medgrid.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.UserRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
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
  void seedsFiveEncodedDemoUsersOnlyOnce() {
    BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    Set<String> usernames = new HashSet<>();
    when(userRepository.existsByUsername(anyString()))
        .thenAnswer(invocation -> usernames.contains(invocation.getArgument(0)));
    when(userRepository.save(any(UserEntity.class)))
        .thenAnswer(
            invocation -> {
              UserEntity user = invocation.getArgument(0);
              usernames.add(user.getUsername());
              return user;
            });
    DemoUserInitializer initializer =
        new DemoUserInitializer(userRepository, passwordEncoder, "demo-password");

    initializer.run();
    initializer.run();

    ArgumentCaptor<UserEntity> savedUsers = ArgumentCaptor.forClass(UserEntity.class);
    verify(userRepository, times(5)).save(savedUsers.capture());
    assertEquals(
        Set.of("admin", "medecin", "infirmier", "accueil", "facturation"),
        savedUsers.getAllValues().stream()
            .map(UserEntity::getUsername)
            .collect(Collectors.toSet()));
    assertTrue(
        savedUsers.getAllValues().stream()
            .allMatch(user -> passwordEncoder.matches("demo-password", user.getPasswordHash())));
    assertEquals(Set.of(Role.ADMIN), savedUsers.getAllValues().get(0).getRoles());
  }
}
