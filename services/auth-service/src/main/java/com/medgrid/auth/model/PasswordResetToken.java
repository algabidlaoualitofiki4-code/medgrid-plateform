package com.medgrid.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {
  @Id private UUID id;

  @Column(nullable = false, unique = true, length = 64)
  private String token;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private UserEntity user;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(nullable = false)
  private boolean used;

  protected PasswordResetToken() {}

  public PasswordResetToken(String token, UserEntity user, Instant expiresAt) {
    this.id = UUID.randomUUID();
    this.token = token;
    this.user = user;
    this.expiresAt = expiresAt;
    this.used = false;
  }

  public boolean isUsableAt(Instant now) {
    return !used && expiresAt.isAfter(now);
  }

  public UserEntity getUser() {
    return user;
  }

  public void markUsed() {
    used = true;
  }
}
