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
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@org.springframework.stereotype.Service
public class Razorpay {

  private final String key, secret, webhook;
  private final RestClient api;

  public Razorpay(org.springframework.core.env.Environment env) {
    key = env.getProperty("RAZORPAY_KEY_ID", "").strip();
    secret = env.getProperty("RAZORPAY_KEY_SECRET", "").strip();
    webhook = env.getProperty("RAZORPAY_WEBHOOK_SECRET", "").strip();
    if (
      env.matchesProfiles("prod | live") ||
      !key.matches("rzp_test_[A-Za-z0-9]+") ||
      secret.isBlank() ||
      webhook.isBlank()
    ) {
      api = null;
      return;
    }
    var factory =
      new org.springframework.http.client.SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(4000);
    factory.setReadTimeout(8000);
    api = RestClient.builder()
      .requestFactory(factory)
      .baseUrl("https://api.razorpay.com/v1")
      .defaultHeaders(h -> h.setBasicAuth(key, secret))
      .build();
  }

  public String key() {
    if (api == null) throw new ResponseStatusException(
      SERVICE_UNAVAILABLE,
      "Configure Razorpay Test Mode keys and a webhook secret in Spring Boot."
    );
    return key;
  }

  public long amount(ShopOrder o) {
    return o.total.movePointRight(2).longValueExact();
  }

  public String create(ShopOrder o) {
    key();
    var response = api
      .post()
      .uri("/orders")
      .body(Map.of("amount", amount(o), "currency", "INR", "receipt", o.number))
      .retrieve()
      .body(JsonNode.class);
    if (
      response == null ||
      !response.path("id").asString("").matches("order_[A-Za-z0-9]+") ||
      !"INR".equals(response.path("currency").asString("")) ||
      response.path("amount").asLong(-1) != amount(o)
    ) {
      throw new ResponseStatusException(
        BAD_GATEWAY,
        "Invalid payment order response"
      );
    }
    return response.get("id").asString();
  }

  public JsonNode fetch(String id) {
    key();
    if (!id.matches("pay_[a-zA-Z0-9]+")) throw new ResponseStatusException(
      BAD_REQUEST
    );
    return api.get().uri("/payments/{id}", id).retrieve().body(JsonNode.class);
  }

  public JsonNode refund(ShopOrder o) {
    key();
    return api
      .post()
      .uri("/payments/{id}/refund", o.payment.gatewayPayment)
      .header("X-Refund-Idempotency", o.number)
      .body(Map.of("amount", amount(o), "receipt", o.number))
      .retrieve()
      .body(JsonNode.class);
  }

  public void verify(byte[] input, String signature, boolean hook) {
    key();
    try {
      var mac = javax.crypto.Mac.getInstance("HmacSHA256");
      mac.init(
        new javax.crypto.spec.SecretKeySpec(
          (hook ? webhook : secret).getBytes(
            java.nio.charset.StandardCharsets.UTF_8
          ),
          "HmacSHA256"
        )
      );
      if (
        signature.matches("[a-fA-F0-9]{64}") &&
        java.security.MessageDigest.isEqual(
          mac.doFinal(input),
          HexFormat.of().parseHex(signature)
        )
      ) return;
    } catch (java.security.GeneralSecurityException ex) {
      throw new IllegalStateException(ex);
    }
    throw new ResponseStatusException(BAD_REQUEST, "Invalid signature");
  }
}
