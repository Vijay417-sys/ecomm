package com.ecomm.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
public class Coupon {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public Instant createdAt = Instant.now(),
    updatedAt = createdAt;

  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
  }

  @Column(unique = true)
  public String code;

  public boolean percent, active;
  public BigDecimal discount, minimum, cap;
  public int maxUses, uses;
  public LocalDate expires;

  @Version
  public long revision;
}
