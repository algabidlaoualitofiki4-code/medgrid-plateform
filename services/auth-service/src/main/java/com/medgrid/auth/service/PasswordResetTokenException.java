package com.medgrid.auth.service;

public class PasswordResetTokenException extends RuntimeException {
  public PasswordResetTokenException() {
    super("The password reset link is invalid or expired");
  }
}
