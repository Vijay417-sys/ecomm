package com.ecomm.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
public class ShopOrder {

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
  public String number;

  @ManyToOne
  public User customer;

  public String returnReason;
  public String address,
    status = "PENDING";
  public BigDecimal total, subtotal;

  @ManyToOne
  @JsonIgnore
  public Coupon coupon;

  @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
  @JoinColumn(name = "order_id")
  public List<OrderItem> items = new ArrayList<>();

  @OneToOne(cascade = CascadeType.ALL)
  public Payment payment = new Payment();

  @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
  @JoinColumn(name = "order_id")
  public Set<AuditLog> history = new LinkedHashSet<>();
}
