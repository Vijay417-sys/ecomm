package com.ecomm.backend.controller;

import com.ecomm.backend.entity.User;
import com.ecomm.backend.repository.UserRepository;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

  private final UserRepository users;

  public AccountController(UserRepository users) {
    this.users = users;
  }

  @GetMapping("/api/auth/me")
  public Map<String, String> me(@AuthenticationPrincipal Jwt jwt) {
    Long userId = Long.valueOf(jwt.getSubject());

    User user = users.findById(userId).orElseThrow();
    return Map.of(
      "userId",
      user.getId().toString(),
      "name",
      user.getName(),
      "email",
      user.getEmail(),
      "role",
      user.getRole().name()
    );
  }
}
