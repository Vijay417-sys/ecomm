package com.ecomm.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import com.ecomm.backend.service.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@SpringBootTest(
  webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
  properties = {
    "spring.datasource.url=jdbc:h2:mem:unit;MODE=MySQL;NON_KEYWORDS=NUMBER",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.jwt.secret-base64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
  }
)
@ActiveProfiles("test")
class EcommBackendApplicationTests {

  @LocalServerPort
  int port;

  @Autowired
  UserRepository users;

  @Autowired
  ProductRepository products;

  @Autowired
  Pricing pricing;

  @MockitoBean
  Razorpay gateway;

  @Test
  void workflow() {
    var api = RestClient.create("http://localhost:" + port + "/api");
    var login = Map.of(
      "email",
      "qa@example.org",
      "password",
      "example123",
      "name",
      "Tester"
    );
    api.post().uri("/auth/register").body(login).retrieve().toBodilessEntity();
    var token = api
      .post()
      .uri("/auth/login")
      .body(login)
      .retrieve()
      .body(JsonNode.class)
      .get("accessToken")
      .asString();
    var client = api
      .mutate()
      .defaultHeaders(h -> h.setBearerAuth(token))
      .build();
    assertEquals(
      403,
      client
        .get()
        .uri("/admin/users")
        .exchange((req, res) -> Integer.valueOf(res.getStatusCode().value()))
        .intValue()
    );
    var user = users.findByEmail(login.get("email")).orElseThrow();
    user.setRole(com.ecomm.backend.enums.Role.ADMIN);
    users.save(user);
    var category = client
      .post()
      .uri("/admin/categories")
      .body(Map.of("name", "Tech", "active", true))
      .retrieve()
      .body(JsonNode.class);
    var p = client
      .post()
      .uri("/admin/products")
      .body(
        Map.of(
          "sku",
          "test",
          "title",
          "Cable",
          "price",
          99,
          "categoryId",
          category.get("id"),
          "images",
          List.of("https://example.org/a.png"),
          "active",
          true,
          "stock",
          3,
          "featured",
          false
        )
      )
      .retrieve()
      .body(JsonNode.class);
    var id = p.get("id").asLong();
    assertEquals(
      400,
      client
        .post()
        .uri("/cart/items")
        .body(Map.of("productId", id, "quantity", 4))
        .exchange((req, res) -> Integer.valueOf(res.getStatusCode().value()))
        .intValue()
    );
    client
      .post()
      .uri("/cart/items")
      .body(Map.of("productId", id, "quantity", 2))
      .retrieve()
      .toBodilessEntity();
    var address = client
      .post()
      .uri("/addresses")
      .body(Map.of("details", "Test street"))
      .retrieve()
      .body(JsonNode.class);
    when(gateway.key()).thenReturn("rzp_test_unit");
    when(gateway.create(any())).thenReturn("order_1");
    when(gateway.amount(any())).thenCallRealMethod();
    var submission = Map.of(
      "addressId",
      address.get("id"),
      "amount",
      1,
      "requestId",
      UUID.randomUUID().toString()
    );
    var o = client
      .post()
      .uri("/orders")
      .body(submission)
      .retrieve()
      .body(JsonNode.class);
    assertEquals(200, o.get("amount").asLong());
    var retry = client
      .post()
      .uri("/orders")
      .body(submission)
      .retrieve()
      .body(JsonNode.class);
    assertEquals(o.get("number"), retry.get("number"));
    verify(gateway, times(1)).create(any());
    var event = Map.of(
      "event",
      "payment.captured",
      "payload",
      Map.of(
        "payment",
        Map.of(
          "entity",
          Map.of(
            "order_id",
            "order_1",
            "id",
            "pay_1",
            "status",
            "captured",
            "currency",
            "INR",
            "amount",
            200
          )
        )
      )
    );
    for (int i = 0; i < 2; i++) api
      .post()
      .uri("/payments/webhook")
      .header("X-Razorpay-Signature", "mock")
      .body(event)
      .retrieve()
      .toBodilessEntity();
    assertEquals(1, products.findById(id).orElseThrow().getStock());
    assertEquals(
      "CONFIRMED",
      client
        .get()
        .uri("/orders")
        .retrieve()
        .body(JsonNode.class)
        .get(0)
        .get("status")
        .asString()
    );
    client
      .put()
      .uri("/orders/" + o.get("number").asString() + "?status=CANCELLED")
      .retrieve()
      .toBodilessEntity();
    assertEquals(3, products.findById(id).orElseThrow().getStock());
  }

  @Test
  void signaturesAndPricing() throws Exception {
    var env = new org.springframework.mock.env.MockEnvironment()
      .withProperty("RAZORPAY_KEY_ID", "rzp_test_unit")
      .withProperty("RAZORPAY_KEY_SECRET", "checkout")
      .withProperty("RAZORPAY_WEBHOOK_SECRET", "hook");
    var r = new Razorpay(env);
    var raw = "order|payment".getBytes();
    for (boolean hook : List.of(true, false)) {
      var mac = javax.crypto.Mac.getInstance("HmacSHA256");
      mac.init(
        new javax.crypto.spec.SecretKeySpec(
          (hook ? "hook" : "checkout").getBytes(),
          "HmacSHA256"
        )
      );
      String sig = HexFormat.of().formatHex(mac.doFinal(raw));
      r.verify(raw, sig, hook);
      assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> r.verify(raw, sig, !hook)
      );
    }
    env.setActiveProfiles("prod", "test");
    var normal = new Pricing(env);
    assertFalse(normal.test);
    var c = new Coupon();
    c.active = true;
    c.maxUses = 1;
    c.expires = java.time.LocalDate.now();
    c.discount = BigDecimal.TEN;
    c.cap = BigDecimal.TEN;
    c.minimum = BigDecimal.ONE;
    c.percent = true;
    assertEquals(new BigDecimal("9.00"), normal.total(BigDecimal.TEN, c));
    assertThrows(
      org.springframework.web.server.ResponseStatusException.class,
      () -> pricing.total(BigDecimal.TEN, c)
    );
  }
}
