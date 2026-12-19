package com.ecomm.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
public class InventoryTransaction {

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
  public Product product;

  public int delta, balance;
  public String reason;
}
