package com.ecomm.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
public class Payment {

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
  public String gatewayOrder;

  @Column(unique = true)
  public String gatewayPayment;

  public String status = "PENDING",
    method,
    refundId,
    refundStatus;
  public Instant paidAt;

  // A signed checkout callback may arrive before automatic capture.
  @JsonIgnore
  public String awaitingCapture;

  @JsonIgnore
  @ElementCollection
  @CollectionTable(
    name = "payment_webhook_event",
    joinColumns = @JoinColumn(name = "payment_id"),
    uniqueConstraints = @UniqueConstraint(
      columnNames = { "payment_id", "event_id" }
    )
  )
  @Column(name = "event_id", nullable = false)
  public Set<String> events = new HashSet<>();

  @com.fasterxml.jackson.annotation.JsonIgnore
  public String keyId;

  @ElementCollection(fetch = FetchType.EAGER)
  public Set<String> failures = new HashSet<>();
}
