package com.ecomm.backend.controller;

import com.ecomm.backend.dto.LoginRequest;
import com.ecomm.backend.service.JwtService;
import com.ecomm.backend.service.LoginService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

  private final LoginService loginService;
  private final JwtService jwtService;

  public LoginController(LoginService loginService, JwtService jwtService) {
    this.loginService = loginService;
    this.jwtService = jwtService;
  }

  @PostMapping({ "/login", "/admin-login" })
  public Map<String, String> login(
    jakarta.servlet.http.HttpServletRequest http,
    @Valid @RequestBody LoginRequest request
  ) {
    var user = loginService.verifyCredentials(request);

    if (
      http.getServletPath().endsWith("/admin-login") &&
      user.getRole() != com.ecomm.backend.enums.Role.ADMIN
    ) throw new org.springframework.web.server.ResponseStatusException(
      org.springframework.http.HttpStatus.FORBIDDEN
    );
    return Map.of(
      "accessToken",
      jwtService.issueToken(user.getId(), user.sessionVersion),
      "tokenType",
      "Bearer"
    );
  }
}
