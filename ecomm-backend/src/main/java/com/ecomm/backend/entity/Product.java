package com.ecomm.backend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @NotBlank
  @Column(nullable = false)
  private String title;

  @NotNull
  @DecimalMin("0.00")
  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal price;

  // Older installations require this column on every product insert.
  @Column(name = "price_paise")
  private Long pricePaise;

  @Column(columnDefinition = "TEXT")
  private String description;

  @NotBlank
  private String category;

  @Column(length = 1000)
  private String image;

  @Min(0)
  private int stock;

  private boolean active = true;

  @Column(unique = true)
  public String sku;

  public String brand;

  @Column(columnDefinition = "boolean default false")
  public boolean featured;

  @Column(columnDefinition = "bigint default 0")
  public long sold;

  @Version
  @Column(columnDefinition = "bigint default 0")
  public long revision;

  public java.time.Instant createdAt = java.time.Instant.now(),
    updatedAt = createdAt;

  @PreUpdate
  void touch() {
    updatedAt = java.time.Instant.now();
  }

  @ManyToOne
  public Category groupRef;

  @OneToMany(
    cascade = CascadeType.ALL,
    orphanRemoval = true,
    fetch = FetchType.EAGER
  )
  @JoinColumn(name = "product_id")
  public java.util.List<ProductImage> images = new java.util.ArrayList<>();

  public boolean isAvailable() {
    return active && stock > 0 && (groupRef == null || groupRef.active);
  }

  public BigDecimal getTestPrice() {
    return BigDecimal.ONE;
  }

  public Product() {}

  public Long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public BigDecimal getPrice() {
    if (price.signum() == 0 && pricePaise != null && pricePaise > 0) {
      return BigDecimal.valueOf(pricePaise, 2);
    }
    return price;
  }

  public void setPrice(BigDecimal price) {
    this.price = price;
    this.pricePaise = price.movePointRight(2).longValueExact();
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public String getImage() {
    return image;
  }

  public void setImage(String image) {
    this.image = image;
  }

  public int getStock() {
    return stock;
  }

  public void setStock(int stock) {
    this.stock = stock;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  public void setId(Long id) {
    this.id = id;
  }
}
