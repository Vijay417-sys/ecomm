package com.ecomm.backend.service;

import com.ecomm.backend.dto.RegisterRequest;
import com.ecomm.backend.entity.User;
import com.ecomm.backend.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistrationService {

  private final UserRepository users;
  private final com.ecomm.backend.repository.CartRepository carts;
  private final com.ecomm.backend.repository.WishlistRepository lists;
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

  public RegistrationService(
    UserRepository users,
    com.ecomm.backend.repository.CartRepository carts,
    com.ecomm.backend.repository.WishlistRepository lists
  ) {
    this.carts = carts;
    this.lists = lists;
    this.users = users;
  }

  @org.springframework.transaction.annotation.Transactional
  public void register(RegisterRequest request) {
    String email = request.email().strip().toLowerCase(Locale.ROOT);
    String password = request.password();

    if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Password must fit within 72 UTF-8 bytes"
      );
    }

    User user = new User(
      request.name().strip(),
      email,
      encoder.encode(password)
    );

    try {
      users.saveAndFlush(user);
      carts.save(new com.ecomm.backend.entity.Cart(user));
      lists.save(new com.ecomm.backend.entity.Wishlist(user));
    } catch (DataIntegrityViolationException ex) {
      throw new ResponseStatusException(
        HttpStatus.CONFLICT,
        "Email is already registered"
      );
    }
  }
}
