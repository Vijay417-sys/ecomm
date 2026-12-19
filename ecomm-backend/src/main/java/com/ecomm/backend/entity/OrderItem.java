package com.ecomm.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
public class OrderItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public Instant createdAt = Instant.now(),
    updatedAt = createdAt;

  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
  }

  @ManyToOne
  @JsonIgnore
  public Product product;

  public String title, sku;
  public BigDecimal price;
  public int quantity;
}
