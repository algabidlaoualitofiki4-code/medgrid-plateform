package com.medgrid.auth.service;

import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.UserRepository;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "medgrid.demo-users.enabled", havingValue = "true")
public class DemoUserInitializer implements CommandLineRunner {
  private static final Logger log = LoggerFactory.getLogger(DemoUserInitializer.class);

  private static final DemoUser ADMIN_USER =
      new DemoUser("admin", "admin@medgrid.local", "Administrateur MedGrid", Role.ADMIN);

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
      log.error("DEMO_USER_PASSWORD is blank; skipping demo user initialization");
      throw new IllegalStateException(
              "Set DEMO_USER_PASSWORD before enabling demo-user initialization");
    }

    log.info("Starting ADMIN account initialization");
    String passwordHash = passwordEncoder.encode(demoPassword);
    var existing =
        userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(
            ADMIN_USER.username(), ADMIN_USER.email());
    if (existing.isEmpty()) {
      userRepository.save(
          new UserEntity(
              UUID.randomUUID(),
              ADMIN_USER.username(),
              ADMIN_USER.email(),
              passwordHash,
              ADMIN_USER.fullName(),
              true,
              Instant.now(),
              Set.of(ADMIN_USER.role())));
      log.info(
          "ADMIN account created: username='{}', email='{}', role='{}'",
          ADMIN_USER.username(),
          ADMIN_USER.email(),
          ADMIN_USER.role());
    } else {
      UserEntity user = existing.get();
      log.info(
          "ADMIN account already present: id='{}', username='{}', email='{}', enabled={}",
          user.getId(),
          user.getUsername(),
          user.getEmail(),
          user.isEnabled());
    }

    log.info("ADMIN account initialization complete: totalUsersInDb={}", userRepository.count());
  }

  private record DemoUser(String username, String email, String fullName, Role role) {}
}