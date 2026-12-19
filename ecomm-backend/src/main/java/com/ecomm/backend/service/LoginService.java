package com.ecomm.backend.service;

import com.ecomm.backend.dto.LoginRequest;
import com.ecomm.backend.entity.User;
import com.ecomm.backend.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginService {

  private final UserRepository users;
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
  private final String fallbackHash = encoder.encode(
    "unused-login-placeholder"
  );

  public LoginService(UserRepository users) {
    this.users = users;
  }

  public User verifyCredentials(LoginRequest request) {
    String email = request.email().strip().toLowerCase(Locale.ROOT);
    String password = request.password();

    if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Password is too long"
      );
    }

    var user = users.findByEmail(email);
    String hash = user.map(User::getPasswordHash).orElse(fallbackHash);
    boolean passwordMatches = encoder.matches(password, hash);

    if (user.isEmpty() || !user.get().enabled || !passwordMatches) {
      throw new ResponseStatusException(
        HttpStatus.UNAUTHORIZED,
        "Invalid email or password"
      );
    }
    return user.orElseThrow();
  }
}
