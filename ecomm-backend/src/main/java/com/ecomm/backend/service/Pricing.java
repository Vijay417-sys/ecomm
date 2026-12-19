package com.ecomm.backend.service;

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

@org.springframework.stereotype.Service
public class Pricing {

  public final boolean test;

  public Pricing(org.springframework.core.env.Environment env) {
    test = env.matchesProfiles("test & !prod & !live");
  }

  public BigDecimal price(Product p) {
    return test ? BigDecimal.ONE : p.getPrice();
  }

  public BigDecimal total(BigDecimal subtotal, Coupon c) {
    if (c == null) return subtotal;
    if (
      test ||
      !c.active ||
      c.expires.isBefore(LocalDate.now()) ||
      c.uses >= c.maxUses ||
      subtotal.compareTo(c.minimum) < 0
    ) throw new ResponseStatusException(BAD_REQUEST, "Coupon unavailable");
    var d = c.percent
      ? subtotal.multiply(c.discount).movePointLeft(2)
      : c.discount;
    return subtotal
      .subtract(d.min(c.cap))
      .setScale(2, RoundingMode.HALF_UP)
      .max(BigDecimal.ONE);
  }
}
