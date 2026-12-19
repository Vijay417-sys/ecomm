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
public class ShopController {

  private final ProductRepository products;
  private final UserRepository users;
  private final WishlistRepository lists;
  private final WishlistItemRepository wishes;
  private final AddressRepository addresses;
  private final CartItemRepository cart;
  private final CategoryRepository categories;
  private final Pricing pricing;
  private final CouponRepository coupons;

  Long uid(Jwt jwt) {
    return Long.valueOf(jwt.getSubject());
  }

  @GetMapping("/health")
  public Map<String, String> health() {
    return Map.of("status", "UP");
  }

  @GetMapping({ "/products", "/admin/products" })
  public Object list(
    jakarta.servlet.http.HttpServletRequest req,
    @RequestParam(defaultValue = "") String q,
    @RequestParam(defaultValue = "") String category,
    @RequestParam(defaultValue = "0") BigDecimal min,
    @RequestParam(defaultValue = "9999999999") BigDecimal max,
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "latest") String sort
  ) {
    boolean admin = req.getServletPath().startsWith("/api/admin/");
    var by = org.springframework.data.domain.Sort.by(
      switch (sort) {
        case "sales" -> "sold";
        case "price", "asc" -> pricing.test && !admin ? "id" : "price";
        default -> "id";
      }
    );
    org.springframework.data.jpa.domain.Specification<Product> spec = (
      p,
      query,
      b
    ) -> {
      var filter = b.or(
        b.like(b.lower(p.get("title")), "%" + q.toLowerCase() + "%"),
        b.like(b.lower(p.get("sku")), "%" + q.toLowerCase() + "%")
      );
      if (!admin) filter = b.and(
        filter,
        b.isTrue(p.get("active")),
        b.or(
          b.isNull(p.get("groupRef")),
          b.isTrue(
            p
              .join("groupRef", jakarta.persistence.criteria.JoinType.LEFT)
              .get("active")
          )
        )
      );
      if (!category.isBlank()) filter = b.and(
        filter,
        b.equal(p.get("category"), category)
      );
      if (sort.equals("featured")) filter = b.and(
        filter,
        b.isTrue(p.get("featured"))
      );
      if (sort.equals("sales")) filter = b.and(filter, b.gt(p.get("sold"), 0));
      if (pricing.test && !admin) return min.compareTo(BigDecimal.ONE) > 0 ||
        max.compareTo(BigDecimal.ONE) < 0
        ? b.disjunction()
        : filter;
      return b.and(filter, b.between(p.get("price"), min, max));
    };
    var result = products.findAll(
      spec,
      org.springframework.data.domain.PageRequest.of(
        Math.max(0, page),
        12,
        sort.equals("asc") ? by : by.descending()
      )
    );
    return Map.of(
      "items",
      result.getContent(),
      "pages",
      result.getTotalPages(),
      "test",
      pricing.test
    );
  }

  @GetMapping("/products/{id}")
  public Product detail(@PathVariable Long id) {
    return products
      .findById(id)
      .filter(p -> p.isActive() && (p.groupRef == null || p.groupRef.active))
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
  }

  @GetMapping("/categories")
  public Object categories() {
    return Map.of(
      "items",
      categories
        .findAll()
        .stream()
        .filter(c -> c.active)
        .toList(),
      "test",
      pricing.test
    );
  }

  @GetMapping("/wishlist")
  public Object wishlist(@AuthenticationPrincipal Jwt j) {
    return wishes
      .findByWishlistId(uid(j))
      .stream()
      .map(w -> w.product)
      .toList();
  }

  @PutMapping("/wishlist/{id}")
  public void wish(@AuthenticationPrincipal Jwt j, @PathVariable Long id) {
    if (wishes.findByWishlistIdAndProductId(uid(j), id).isEmpty()) {
      var w = new WishlistItem();
      w.wishlist = lists.getReferenceById(uid(j));
      w.product = detail(id);
      wishes.save(w);
    }
  }

  @DeleteMapping("/wishlist/{id}")
  public void remove(@AuthenticationPrincipal Jwt j, @PathVariable Long id) {
    wishes.findByWishlistIdAndProductId(uid(j), id).ifPresent(wishes::delete);
  }

  @GetMapping("/addresses")
  public Object addresses(@AuthenticationPrincipal Jwt j) {
    return addresses.findByUserId(uid(j));
  }

  Address owned(Long id, Jwt j) {
    return addresses
      .findById(id)
      .filter(a -> a.user.getId().equals(uid(j)))
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
  }

  public record Details(Long id, @NotBlank @Size(max = 250) String details) {}

  @PostMapping("/addresses")
  public Address address(
    @AuthenticationPrincipal Jwt j,
    @RequestBody @Valid Details d
  ) {
    var a = d.id == null ? new Address() : owned(d.id, j);
    a.user = users.getReferenceById(uid(j));
    a.details = d.details;
    return addresses.save(a);
  }

  @DeleteMapping("/addresses/{id}")
  public void delete(@AuthenticationPrincipal Jwt j, @PathVariable Long id) {
    addresses.delete(owned(id, j));
  }

  @GetMapping("/cart/summary")
  public Object summary(
    @AuthenticationPrincipal Jwt j,
    @RequestParam(defaultValue = "") String code
  ) {
    var items = cart.findByCartId(uid(j));
    var subtotal = items
      .stream()
      .map(i ->
        pricing
          .price(i.getProduct())
          .multiply(BigDecimal.valueOf(i.getQuantity()))
      )
      .reduce(BigDecimal.ZERO, BigDecimal::add);
    return Map.of(
      "items",
      items,
      "subtotal",
      subtotal,
      "total",
      pricing.total(
        subtotal,
        code.isBlank()
          ? null
          : coupons
              .findByCode(code)
              .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST))
      ),
      "test",
      pricing.test
    );
  }

  public record Profile(
    @NotBlank @Size(max = 100) String name,
    String currentPassword,
    @Size(min = 8, max = 72) String password
  ) {}

  @PutMapping("/users/me")
  public void profile(
    @AuthenticationPrincipal Jwt j,
    @Valid @RequestBody Profile d
  ) {
    var u = users.findById(uid(j)).orElseThrow();
    u.setName(d.name.strip());
    if (d.password != null) {
      var encoder =
        new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
      if (
        d.currentPassword == null ||
        !encoder.matches(d.currentPassword, u.getPasswordHash()) ||
        d.password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
      ) throw new ResponseStatusException(BAD_REQUEST);
      u.setPasswordHash(encoder.encode(d.password));
    }
  }
}
