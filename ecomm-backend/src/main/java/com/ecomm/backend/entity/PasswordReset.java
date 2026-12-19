package com.ecomm.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class PasswordReset {

  @Id
  public String tokenHash;

  @ManyToOne(optional = false)
  public User user;

  @Column(nullable = false)
  public Instant expiresAt;

  public PasswordReset() {}

  public PasswordReset(String hash, User user) {
    this.tokenHash = hash;
    this.user = user;
    this.expiresAt = Instant.now().plusSeconds(900);
  }
}
