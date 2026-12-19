package com.ecomm.backend.controller;

import com.ecomm.backend.entity.CartItem;
import com.ecomm.backend.entity.Product;
import com.ecomm.backend.entity.User;
import com.ecomm.backend.repository.CartItemRepository;
import com.ecomm.backend.repository.ProductRepository;
import com.ecomm.backend.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/cart")
@org.springframework.transaction.annotation.Transactional
public class CartController {

  private final CartItemRepository cartItems;
  private final ProductRepository products;
  private final com.ecomm.backend.repository.CartRepository users;

  public CartController(
    CartItemRepository cartItems,
    ProductRepository products,
    com.ecomm.backend.repository.CartRepository users
  ) {
    this.cartItems = cartItems;
    this.products = products;
    this.users = users;
  }

  // Get logged-in user's cart
  @GetMapping
  public List<CartItem> getCart(@AuthenticationPrincipal Jwt jwt) {
    Long userId = getUserId(jwt);

    return cartItems.findByCartId(userId);
  }

  // Add product to cart
  @PostMapping("/items")
  public CartItem addToCart(
    @AuthenticationPrincipal Jwt jwt,
    @Valid @RequestBody AddCartItemRequest request
  ) {
    Long userId = getUserId(jwt);

    var user = users
      .findById(userId)
      .orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found")
      );

    Product product = products
      .findById(request.productId())
      .orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")
      );

    if (!product.isAvailable() || request.quantity() > product.getStock()) {
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Product is not available"
      );
    }

    CartItem cartItem = cartItems
      .findByCartIdAndProductId(userId, product.getId())
      .orElse(null);

    if (cartItem == null) {
      cartItem = new CartItem(user, product, request.quantity());
    } else {
      long newQuantity = (long) cartItem.getQuantity() + request.quantity();

      if (newQuantity > product.getStock()) {
        throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Requested quantity is greater than available stock"
        );
      }

      cartItem.setQuantity((int) newQuantity);
    }

    return cartItems.save(cartItem);
  }

  // Update product quantity
  @PutMapping("/items/{productId}")
  public CartItem updateCartItem(
    @AuthenticationPrincipal Jwt jwt,
    @PathVariable Long productId,
    @Valid @RequestBody UpdateCartItemRequest request
  ) {
    Long userId = getUserId(jwt);

    CartItem cartItem = cartItems
      .findByCartIdAndProductId(userId, productId)
      .orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found")
      );

    if (
      !cartItem.getProduct().isAvailable() ||
      request.quantity() > cartItem.getProduct().getStock()
    ) {
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Requested quantity is greater than available stock"
      );
    }

    cartItem.setQuantity(request.quantity());

    return cartItems.save(cartItem);
  }

  // Remove product from cart
  @DeleteMapping("/items/{productId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void removeFromCart(
    @AuthenticationPrincipal Jwt jwt,
    @PathVariable Long productId
  ) {
    Long userId = getUserId(jwt);

    CartItem cartItem = cartItems
      .findByCartIdAndProductId(userId, productId)
      .orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found")
      );

    cartItems.delete(cartItem);
  }

  private Long getUserId(Jwt jwt) {
    if (jwt == null || jwt.getSubject() == null) {
      throw new ResponseStatusException(
        HttpStatus.UNAUTHORIZED,
        "User is not authenticated"
      );
    }

    try {
      return Long.valueOf(jwt.getSubject());
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(
        HttpStatus.UNAUTHORIZED,
        "Invalid user token"
      );
    }
  }

  public record AddCartItemRequest(
    @NotNull Long productId,
    @Min(1) int quantity
  ) {}

  public record UpdateCartItemRequest(@Min(1) int quantity) {}
}
