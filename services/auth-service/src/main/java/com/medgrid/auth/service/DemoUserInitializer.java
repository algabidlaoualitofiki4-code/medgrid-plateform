package com.medgrid.auth.service;

import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "medgrid.demo-users.enabled", havingValue = "true")
public class DemoUserInitializer implements CommandLineRunner {
  private static final List<DemoUser> DEMO_USERS =
      List.of(
          new DemoUser("admin", "admin@medgrid.local", "Administrateur MedGrid", Role.ADMIN),
          new DemoUser("medecin", "medecin@medgrid.local", "Médecin Démo", Role.MEDECIN),
          new DemoUser("infirmier", "infirmier@medgrid.local", "Infirmier Démo", Role.INFIRMIER),
          new DemoUser("accueil", "accueil@medgrid.local", "Accueil Démo", Role.ACCUEIL),
          new DemoUser(
              "facturation", "facturation@medgrid.local", "Facturation Démo", Role.FACTURATION));

  private final UserRepository userRepository;
  private final BCryptPasswordEncoder passwordEncoder;
  private final String demoPassword;

  public DemoUserInitializer(
      UserRepository userRepository,
      BCryptPasswordEncoder passwordEncoder,
      @Value("${medgrid.demo-users.password:}") String demoPassword) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.demoPassword = demoPassword;
  }

  @Override
  public void run(String... args) {
    if (demoPassword.isBlank()) {
      throw new IllegalStateException(
          "Set DEMO_USER_PASSWORD before enabling demo-user initialization");
    }

    String passwordHash = passwordEncoder.encode(demoPassword);
    for (DemoUser demoUser : DEMO_USERS) {
      if (!userRepository.existsByUsername(demoUser.username())) {
        userRepository.save(
            new UserEntity(
                UUID.randomUUID(),
                demoUser.username(),
                demoUser.email(),
                passwordHash,
                demoUser.fullName(),
                true,
                Instant.now(),
                Set.of(demoUser.role())));
      }
    }
  }

  private record DemoUser(String username, String email, String fullName, Role role) {}
}
