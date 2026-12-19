package com.ecomm.backend.controller;

import com.ecomm.backend.service.PasswordResetService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {

  private final PasswordResetService service;

  public PasswordResetController(PasswordResetService service) {
    this.service = service;
  }

  public record EmailRequest(@NotBlank @Email @Size(max = 254) String email) {}

  public record ResetRequest(
    @NotBlank @Size(max = 128) String token,
    @NotBlank @Size(min = 8, max = 72) String password
  ) {}

  @PostMapping("/forgot-password")
  public Map<String, String> forgot(@Valid @RequestBody EmailRequest request) {
    service.request(request.email());
    return Map.of(
      "message",
      "If an account exists for that email, a reset link will be sent."
    );
  }

  @PostMapping("/reset-password")
  public Map<String, String> reset(@Valid @RequestBody ResetRequest request) {
    service.reset(request.token(), request.password());
    return Map.of("message", "Password updated");
  }
}
