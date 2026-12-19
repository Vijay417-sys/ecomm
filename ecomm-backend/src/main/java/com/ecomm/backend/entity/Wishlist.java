package com.ecomm.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class Wishlist {

  @Id
  public Long id;

  @OneToOne
  @MapsId
  @JoinColumn(name = "user_id")
  public User user;

  public Instant createdAt = Instant.now();

  protected Wishlist() {}

  public Wishlist(User u) {
    user = u;
  }
}
