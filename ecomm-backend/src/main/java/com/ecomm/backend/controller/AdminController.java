package com.ecomm.backend.controller;

import static org.springframework.http.HttpStatus.*;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import com.ecomm.backend.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Transactional
@RequestMapping("/api")
@lombok.RequiredArgsConstructor
public class AdminController {

  private final ProductRepository products;
  private final UserRepository users;
  private final CategoryRepository categories;
  private final CouponRepository coupons;
  private final InventoryTransactionRepository stock;
  private final ShopOrderRepository orders;
  private final CartItemRepository cart;

  @GetMapping("/admin/check")
  public Map<String, Boolean> check() {
    return Map.of("admin", true);
  }

  @GetMapping("/admin/users")
  public List<User> users() {
    return users.findAll();
  }

  @PutMapping("/admin/users/{id}")
  public void user(
    @AuthenticationPrincipal Jwt j,
    @PathVariable Long id,
    @RequestParam boolean enabled,
    @RequestParam com.ecomm.backend.enums.Role role
  ) {
    if (id.toString().equals(j.getSubject())) throw new ResponseStatusException(
      CONFLICT
    );
    var u = users.findById(id).orElseThrow();
    u.sessionVersion++;
    u.enabled = enabled;
    u.setRole(role);
  }

  @GetMapping("/admin/categories")
  public Object categories() {
    return categories.findAll();
  }

  record Group(
    Long id,
    @NotBlank @Size(max = 100) String name,
    boolean active
  ) {}

  @PostMapping("/admin/categories")
  public Category group(@Valid @RequestBody Group d) {
    var c =
      d.id == null ? new Category() : categories.findById(d.id).orElseThrow();
    c.name = d.name.strip();
    c.active = d.active;
    if (d.id != null) products
      .findByGroupRef(c)
      .forEach(p -> p.setCategory(c.name));
    return categories.save(c);
  }

  @DeleteMapping("/admin/categories/{id}")
  public void remove(@PathVariable Long id) {
    var c = categories.findById(id).orElseThrow();
    if (
      !products.findByGroupRef(c).isEmpty()
    ) throw new ResponseStatusException(CONFLICT);
    categories.delete(c);
  }

  record Item(
    Long id,
    @NotBlank @Size(max = 200) String title,
    @NotBlank @Size(max = 80) String sku,
    @Size(max = 100) String brand,
    @NotNull Long categoryId,
    @NotNull
    @DecimalMin("1")
    @Digits(integer = 10, fraction = 2)
    BigDecimal price,
    @Min(0) int stock,
    boolean active,
    boolean featured,
    @Size(max = 5000) String description,
    @NotEmpty
    @Size(max = 8)
    List<@Pattern(
      regexp = "https://[^ ]{1,240}|/api/images/[a-f0-9-]+[.]png|/images/[a-z0-9-]+[.]jpg"
    ) @NotNull String> images
  ) {}

  @PostMapping("/admin/products")
  public Product save(@RequestBody @Valid Item d) {
    var p =
      d.id == null
        ? new Product()
        : products.findLockedById(d.id).orElseThrow();
    var before = p.getStock();
    p.setTitle(d.title);
    p.sku = d.sku;
    p.brand = d.brand;
    p.setDescription(d.description);
    p.groupRef = categories.findById(d.categoryId).orElseThrow();
    p.setCategory(p.groupRef.name);
    p.setActive(d.active);
    p.featured = d.featured;
    p.setPrice(d.price);
    p.setStock(d.stock);
    p.setImage(d.images.getFirst());
    p.images.clear();
    for (String url : d.images) {
      var i = new ProductImage();
      i.url = url;
      p.images.add(i);
    }
    products.save(p);
    if (before != d.stock) {
      var t = new InventoryTransaction();
      t.product = p;
      t.delta = d.stock - before;
      t.balance = d.stock;
      t.reason = "Admin adjustment";
      stock.save(t);
    }
    return p;
  }

  @DeleteMapping("/admin/products/{id}")
  public void archive(@PathVariable Long id) {
    products.findById(id).orElseThrow().setActive(false);
  }

  @GetMapping("/admin/inventory")
  public Object transactions() {
    return stock.findAll();
  }

  @GetMapping("/admin/coupons")
  public Object coupons() {
    return coupons.findAll();
  }

  record Offer(
    Long id,
    @NotBlank @Size(max = 40) String code,
    boolean active,
    boolean percent,
    @NotNull @Positive BigDecimal discount,
    @NotNull @Positive BigDecimal cap,
    @NotNull @PositiveOrZero BigDecimal minimum,
    @Positive int maxUses,
    @NotNull LocalDate expires
  ) {}

  @PostMapping("/admin/coupons")
  public Coupon offer(@Valid @RequestBody Offer d) {
    if (
      d.percent && d.discount.doubleValue() > 100
    ) throw new ResponseStatusException(BAD_REQUEST);
    var c = d.id == null ? new Coupon() : coupons.findById(d.id).orElseThrow();
    c.code = d.code;
    c.percent = d.percent;
    c.discount = d.discount;
    c.cap = d.cap;
    c.minimum = d.minimum;
    c.expires = d.expires;
    c.active = d.active;
    c.maxUses = d.maxUses;
    return coupons.save(c);
  }

  @DeleteMapping("/admin/coupons/{id}")
  public void delete(@PathVariable Long id) {
    var c = coupons.findById(id).orElseThrow();
    if (c.uses > 0) c.active = false;
    else coupons.delete(c);
  }

  @GetMapping({ "/admin/stats", "/admin/dashboard", "/admin/reports" })
  public Object stats() {
    var all = orders.findAll();
    var catalog = products.findAll();
    return Map.of(
      "users",
      users.count(),
      "products",
      catalog.size(),
      "orders",
      all.size(),
      "cartItems",
      cart.count(),
      "lowStock",
      catalog
        .stream()
        .filter(p -> p.getStock() < 5)
        .count(),
      "revenue",
      all
        .stream()
        .filter(o -> "PAID".equals(o.payment.status))
        .map(o -> o.total)
        .reduce(BigDecimal.ZERO, BigDecimal::add),
      "catalog",
      catalog
    );
  }
}
