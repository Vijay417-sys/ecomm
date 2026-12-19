package com.ecomm.backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(
  name = "cart_items",
  uniqueConstraints = @UniqueConstraint(
    columnNames = { "user_id", "product_id" }
  )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CartItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(optional = false)
  @com.fasterxml.jackson.annotation.JsonIgnore
  @jakarta.persistence.JoinColumn(name = "user_id")
  private Cart cart;

  public CartItem(Cart u, Product p, int q) {
    cart = u;
    product = p;
    quantity = q;
  }

  @ManyToOne(optional = false)
  private Product product;

  private int quantity;

  private LocalDateTime addedAt = LocalDateTime.now();

  // getters and setters
}
