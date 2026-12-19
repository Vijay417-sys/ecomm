package com.ecomm.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class Cart {

  @Id
  public Long id;

  @OneToOne
  @MapsId
  @JoinColumn(name = "user_id")
  public User user;

  public Instant createdAt = Instant.now();

  protected Cart() {}

  public Cart(User u) {
    user = u;
  }
}
