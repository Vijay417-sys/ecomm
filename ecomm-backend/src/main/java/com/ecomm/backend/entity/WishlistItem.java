package com.ecomm.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(
  uniqueConstraints = @UniqueConstraint(
    columnNames = { "user_id", "product_id" }
  )
)
public class WishlistItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public Instant createdAt = Instant.now(),
    updatedAt = createdAt;

  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
  }

  @ManyToOne(optional = false)
  @JoinColumn(name = "user_id")
  @JsonIgnore
  public Wishlist wishlist;

  @ManyToOne
  public Product product;
}
