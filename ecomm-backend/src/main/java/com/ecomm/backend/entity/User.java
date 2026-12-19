package com.ecomm.backend.entity;

import com.ecomm.backend.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(nullable = false, unique = true, length = 254)
  private String email;

  @Column(name = "password_hash", nullable = false, length = 255)
  private String passwordHash;

  @jakarta.persistence.ManyToOne(optional = false)
  @jakarta.persistence.JoinColumn(name = "role")
  private AccountRole access = new AccountRole(Role.USER);

  @Column(columnDefinition = "boolean default true")
  public boolean enabled = true;

  @com.fasterxml.jackson.annotation.JsonIgnore
  @Column(columnDefinition = "bigint default 0")
  public long sessionVersion;

  public java.time.Instant registered = java.time.Instant.now();

  public void setRole(Role role) {
    this.access = new AccountRole(role);
  }

  public void setName(String name) {
    this.name = name;
  }

  protected User() {
    // Required by JPA.
  }

  public User(String name, String email, String passwordHash) {
    this.name = name;
    this.email = email;
    this.passwordHash = passwordHash;
  }

  public void setPasswordHash(String hash) {
    this.passwordHash = hash;
    sessionVersion++;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String getPasswordHash() {
    return passwordHash;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getEmail() {
    return email;
  }

  public Role getRole() {
    return access.code;
  }
}
