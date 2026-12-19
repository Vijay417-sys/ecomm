package com.ecomm.backend.controller;

import static org.springframework.http.HttpStatus.*;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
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

@RestControllerAdvice
public class Errors {

  @ExceptionHandler(NoSuchElementException.class)
  @ResponseStatus(NOT_FOUND)
  public Map<String, String> missing() {
    return Map.of("detail", "Record not found");
  }

  @ExceptionHandler({
    org.springframework.dao.DataIntegrityViolationException.class,
    org.springframework.dao.OptimisticLockingFailureException.class,
  })
  @ResponseStatus(CONFLICT)
  public Map<String, String> conflict() {
    return Map.of("detail", "Duplicate or changed record");
  }

  @ExceptionHandler(org.springframework.web.client.RestClientException.class)
  @ResponseStatus(BAD_GATEWAY)
  public Map<String, String> gateway() {
    return Map.of(
      "detail",
      "Payment service unavailable. Check your order before retrying."
    );
  }
}
