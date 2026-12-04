package com.medgrid.auth.repository;

import com.medgrid.auth.model.PasswordResetToken;
import com.medgrid.auth.model.UserEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
  Optional<PasswordResetToken> findByToken(String token);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select token from PasswordResetToken token where token.token = :token")
  Optional<PasswordResetToken> findByTokenForUpdate(@Param("token") String token);

  long deleteByUser(UserEntity user);
}
