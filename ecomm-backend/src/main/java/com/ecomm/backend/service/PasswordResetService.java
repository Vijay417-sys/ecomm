package com.ecomm.backend.service;

import com.ecomm.backend.entity.PasswordReset;
import com.ecomm.backend.repository.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PasswordResetService {

  private final UserRepository users;
  private final PasswordResetRepository resets;
  private final JavaMailSender mail;
  private final String baseUrl, from;
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

  public PasswordResetService(
    UserRepository users,
    PasswordResetRepository resets,
    JavaMailSender mail,
    @Value("${app.reset.base-url}") String baseUrl,
    @Value("${app.reset.from}") String from
  ) {
    this.users = users;
    this.resets = resets;
    this.mail = mail;
    this.baseUrl = baseUrl;
    this.from = from;
  }

  static String hash(String token) {
    try {
      return HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(
          token.getBytes(StandardCharsets.UTF_8)
        )
      );
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  @Transactional
  public void request(String email) {
    users
      .findByEmail(email.strip().toLowerCase(Locale.ROOT))
      .ifPresent(user -> {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String token = Base64.getUrlEncoder()
          .withoutPadding()
          .encodeToString(bytes);
        PasswordReset reset = new PasswordReset(hash(token), user);
        resets.saveAndFlush(reset);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email.strip().toLowerCase(Locale.ROOT));
        message.setSubject("Reset your password");
        message.setText(
          "Reset your password within 15 minutes: " +
            baseUrl +
            "/reset-password#token=" +
            token
        );
        try {
          mail.send(message);
        } catch (org.springframework.mail.MailException ex) {
          resets.delete(reset);
          org.slf4j.LoggerFactory.getLogger(getClass()).warn(
            "Password reset email delivery failed"
          );
        }
      });
  }

  @Transactional
  public void reset(String token, String password) {
    if (
      password.getBytes(StandardCharsets.UTF_8).length > 72
    ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    PasswordReset reset = resets
      .findLocked(hash(token))
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
    if (
      !reset.expiresAt.isAfter(Instant.now())
    ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    reset.user.setPasswordHash(encoder.encode(password));
    users.save(reset.user);
    resets.deleteAllByUserId(reset.user.getId());
  }
}
