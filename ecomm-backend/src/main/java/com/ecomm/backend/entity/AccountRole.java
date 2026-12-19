package com.ecomm.backend.entity;

import com.ecomm.backend.enums.Role;
import jakarta.persistence.*;

@Entity
public class AccountRole {

  @Id
  @Enumerated(EnumType.STRING)
  public Role code;

  protected AccountRole() {}

  public AccountRole(Role role) {
    code = role;
  }
}
