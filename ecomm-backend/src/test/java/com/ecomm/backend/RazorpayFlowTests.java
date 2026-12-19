package com.ecomm.backend;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import com.ecomm.backend.service.*;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.client.*;
import tools.jackson.databind.*;

@SpringBootTest(
  webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
  properties = {
    "spring.datasource.url=jdbc:h2:mem:payment;MODE=MySQL;NON_KEYWORDS=NUMBER",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "RAZORPAY_KEY_ID=rzp_test_local",
  }
)
@ActiveProfiles("test")
class RazorpayFlowTests {

  static final String apiSecret = UUID.randomUUID().toString(),
    hookSecret = UUID.randomUUID().toString();

  @DynamicPropertySource
  static void secrets(DynamicPropertyRegistry env) {
    env.add("RAZORPAY_KEY_SECRET", () -> apiSecret);
    env.add("RAZORPAY_WEBHOOK_SECRET", () -> hookSecret);
    env.add("app.jwt.secret-base64", () ->
      Base64.getEncoder().encodeToString(apiSecret.getBytes(UTF_8))
    );
  }

  @LocalServerPort
  int port;

  @Autowired
  ProductRepository products;

  @Autowired
  ObjectMapper json;

  @MockitoSpyBean
  Razorpay gateway;

  RestClient api, buyer;
  String number,
    provider = "order_" + UUID.randomUUID().toString().replace("-", "");
  Long product;
  int stock;

  String sign(String key, String data) {
    try {
      var mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key.getBytes(UTF_8), "HmacSHA256"));
      return HexFormat.of().formatHex(mac.doFinal(data.getBytes(UTF_8)));
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  RestClient register() {
    var form = Map.of(
      "email",
      UUID.randomUUID() + "@example.org",
      "name",
      "Customer",
      "password",
      UUID.randomUUID().toString()
    );
    api.post().uri("/auth/register").body(form).retrieve().toBodilessEntity();
    var token = api
      .post()
      .uri("/auth/login")
      .body(form)
      .retrieve()
      .body(JsonNode.class)
      .get("accessToken")
      .asString();
    return api
      .mutate()
      .defaultHeaders(h -> h.setBearerAuth(token))
      .build();
  }

  @BeforeEach
  void checkout() {
    api = RestClient.create("http://127.0.0.1:" + port + "/api");
    buyer = register();
    var item = products.findAll().getFirst();
    product = item.getId();
    stock = item.getStock();
    buyer
      .post()
      .uri("/cart/items")
      .body(Map.of("productId", product, "quantity", 1))
      .retrieve()
      .toBodilessEntity();
    var address = buyer
      .post()
      .uri("/addresses")
      .body(Map.of("details", "QA address"))
      .retrieve()
      .body(JsonNode.class);
    doReturn(provider).when(gateway).create(any());
    var response = buyer
      .post()
      .uri("/orders")
      .body(
        Map.of(
          "addressId",
          address.get("id"),
          "requestId",
          UUID.randomUUID(),
          "price",
          0
        )
      )
      .retrieve()
      .body(JsonNode.class);
    number = response.get("number").asString();
    assertEquals(100, response.get("amount").asLong());
    assertEquals("INR", response.get("currency").asString());
  }

  JsonNode payment(String status, int amount, String order, String currency) {
    return json.valueToTree(
      Map.of(
        "id",
        "pay_" + provider,
        "order_id",
        order,
        "currency",
        currency,
        "amount",
        amount,
        "status",
        status,
        "method",
        "upi"
      )
    );
  }

  JsonNode valid() {
    return payment("captured", 100, provider, "INR");
  }

  String body(String type, JsonNode payment) {
    return json.writeValueAsString(
      Map.of(
        "event",
        type,
        "payload",
        Map.of("payment", Map.of("entity", payment))
      )
    );
  }

  int hook(String event, String raw, String sig) {
    return api
      .post()
      .uri("/payments/webhook")
      .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
      .header("X-Razorpay-Event-Id", event)
      .header("X-Razorpay-Signature", sig)
      .body(raw.getBytes(UTF_8))
      .exchange((req, res) -> Integer.valueOf(res.getStatusCode().value()));
  }

  int deliver(String type, String event, JsonNode p) {
    var raw = body(type, p);
    return hook(event, raw, sign(hookSecret, raw));
  }

  int verifyWith(RestClient client, String signature) {
    return client
      .post()
      .uri("/payments/" + number + "/verify")
      .body(
        Map.of(
          "razorpay_payment_id",
          "pay_" + provider,
          "razorpay_signature",
          signature
        )
      )
      .exchange((req, res) -> Integer.valueOf(res.getStatusCode().value()));
  }

  String signature() {
    return sign(apiSecret, provider + "|pay_" + provider);
  }

  JsonNode detail() {
    return buyer
      .get()
      .uri("/orders/" + number)
      .retrieve()
      .body(JsonNode.class);
  }

  void confirmed() {
    assertEquals("PAID", detail().at("/payment/status").asString());
    assertEquals("CONFIRMED", detail().get("status").asString());
    assertEquals(
      stock - 1,
      products.findById(product).orElseThrow().getStock()
    );
    assertTrue(
      buyer.get().uri("/cart").retrieve().body(JsonNode.class).isEmpty()
    );
  }

  @Test
  void rejectsWrongOwnerAndInvalidSignatures() {
    var other = register();
    assertEquals(404, verifyWith(other, signature()));
    assertEquals(
      404,
      assertThrows(HttpClientErrorException.class, () ->
        other
          .post()
          .uri("/payments/" + number + "/retry")
          .retrieve()
          .toBodilessEntity()
      )
        .getStatusCode()
        .value()
    );
    assertEquals(
      404,
      assertThrows(HttpClientErrorException.class, () ->
        other
          .get()
          .uri("/orders/" + number)
          .retrieve()
          .toBodilessEntity()
      )
        .getStatusCode()
        .value()
    );
    assertEquals(401, verifyWith(api, signature()));
    assertEquals(400, verifyWith(buyer, "0".repeat(64)));
    var raw = body("payment.captured", valid());
    assertEquals(400, hook("tampered", raw + " ", sign(hookSecret, raw)));
    verify(gateway, never()).fetch(anyString());
    assertEquals("PENDING", detail().at("/payment/status").asString());
  }

  @Test
  void rejectsMismatchesAndWaitsForCapture() {
    for (var p : List.of(
      payment("captured", 101, provider, "INR"),
      payment("captured", 100, "order_other", "INR"),
      payment("captured", 100, provider, "USD")
    )) {
      doReturn(p).when(gateway).fetch(anyString());
      assertEquals(409, verifyWith(buyer, signature()));
    }
    doReturn(payment("authorized", 100, provider, "INR"))
      .when(gateway)
      .fetch(anyString());
    assertEquals(200, verifyWith(buyer, signature()));
    assertEquals("AWAITING_CAPTURE", detail().at("/payment/status").asString());
    assertEquals(stock, products.findById(product).orElseThrow().getStock());
    assertEquals(
      1,
      buyer.get().uri("/cart").retrieve().body(JsonNode.class).size()
    );
    doReturn(valid()).when(gateway).fetch(anyString());
    buyer
      .post()
      .uri("/payments/" + number + "/refresh")
      .retrieve()
      .toBodilessEntity();
    assertEquals(200, deliver("order.paid", "late", valid()));
    confirmed();
  }

  @Test
  void failedRetryWebhookFirstAndLateFailure() {
    var failure = payment("failed", 100, provider, "INR").deepCopy();
    ((tools.jackson.databind.node.ObjectNode) failure).put("id", "pay_failed");
    assertEquals(200, deliver("payment.failed", "failed", failure));
    assertEquals("FAILED", detail().at("/payment/status").asString());
    assertEquals(
      provider,
      buyer
        .post()
        .uri("/payments/" + number + "/retry")
        .retrieve()
        .body(JsonNode.class)
        .get("order_id")
        .asString()
    );
    assertEquals(200, deliver("payment.captured", "captured", valid()));
    assertEquals(200, deliver("payment.captured", "captured", valid()));
    assertEquals(200, verifyWith(buyer, signature()));
    assertEquals(200, deliver("payment.failed", "delayed", failure));
    confirmed();
  }

  @RepeatedTest(3)
  void racingCallbackAndWebhook() throws Exception {
    doReturn(valid()).when(gateway).fetch(anyString());
    var barrier = new CyclicBarrier(2);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var a = pool.submit(() -> {
        barrier.await();
        return verifyWith(buyer, signature());
      });
      var b = pool.submit(() -> {
        barrier.await();
        return deliver("payment.captured", "concurrent", valid());
      });
      assertEquals(200, a.get(15, TimeUnit.SECONDS));
      assertEquals(200, b.get(15, TimeUnit.SECONDS));
    }
    confirmed();
  }
}
