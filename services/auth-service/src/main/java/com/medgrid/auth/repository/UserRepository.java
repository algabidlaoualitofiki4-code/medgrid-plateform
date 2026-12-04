package com.medgrid.auth.repository;

import com.medgrid.auth.model.UserEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {
  Optional<UserEntity> findByUsername(String username);

  Optional<UserEntity> findByUsernameIgnoreCaseOrEmailIgnoreCase(String username, String email);

  Optional<UserEntity> findByEmailIgnoreCase(String email);

  boolean existsByUsernameIgnoreCase(String username);

  boolean existsByEmailIgnoreCase(String email);

  List<UserEntity> findAllByOrderByUsernameAsc();
}
