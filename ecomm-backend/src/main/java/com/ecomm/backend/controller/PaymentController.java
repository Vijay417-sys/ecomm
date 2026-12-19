package com.ecomm.backend.controller;

import static org.springframework.http.HttpStatus.*;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import com.ecomm.backend.service.*;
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

@RestController
@Transactional(
  isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED
)
@RequestMapping("/api")
@lombok.RequiredArgsConstructor
public class PaymentController {

  private final ShopOrderRepository orders;
  private final CartRepository carts;
  private final CartItemRepository cart;
  private final ProductRepository products;
  private final AddressRepository addresses;
  private final CouponRepository coupons;
  private final Pricing pricing;
  private final Razorpay gateway;
  private final InventoryTransactionRepository stock;
  private final ReturnRequestRepository returns;
  private final tools.jackson.databind.ObjectMapper json;

  Long uid(Jwt j) {
    return Long.valueOf(j.getSubject());
  }

  ShopOrder owned(String number, Jwt j) {
    return orders
      .findLockedByNumber(number)
      .filter(o -> o.customer.getId().equals(uid(j)))
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
  }

  void event(ShopOrder o, String status, String actor) {
    o.status = status;
    var log = new AuditLog();
    log.actor = actor;
    log.status = status;
    o.history.add(log);
  }

  @GetMapping({ "/orders", "/payments" })
  public Object mine(@AuthenticationPrincipal Jwt j) {
    return orders.findByCustomerIdOrderByIdDesc(uid(j));
  }

  @GetMapping({ "/admin/orders", "/admin/payments" })
  public Object all() {
    return orders.findAll(
      org.springframework.data.domain.Sort.by("id").descending()
    );
  }

  @GetMapping("/orders/{number}")
  public ShopOrder detail(
    @AuthenticationPrincipal Jwt j,
    @PathVariable String number
  ) {
    return owned(number, j);
  }

  record Checkout(
    @NotNull Long addressId,
    String code,
    @NotNull UUID requestId,
    BigDecimal expectedTotal
  ) {}

  @PostMapping("/orders")
  @ResponseStatus(CREATED)
  public Object create(
    @AuthenticationPrincipal Jwt j,
    @Valid @RequestBody Checkout d
  ) {
    gateway.key();
    // Repeating a checkout submission must reuse the same gateway order.
    carts.findLockedById(uid(j)).orElseThrow();
    String number = UUID.nameUUIDFromBytes(
      (j.getSubject() + ":" + d.requestId).getBytes(
        java.nio.charset.StandardCharsets.UTF_8
      )
    ).toString();
    var prior = orders.findLockedByNumber(number);
    if (prior.isPresent()) {
      if (
        !prior.get().customer.getId().equals(uid(j))
      ) throw new ResponseStatusException(CONFLICT);
      return checkout(prior.get());
    }
    var a = addresses
      .findById(d.addressId)
      .filter(x -> x.user.getId().equals(uid(j)))
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    var o = new ShopOrder();
    o.customer = a.user;
    o.address = a.details;
    o.number = number;
    o.subtotal = BigDecimal.ZERO;
    for (var line : cart.findByCartId(uid(j))) {
      var p = line.getProduct();
      if (
        !p.isAvailable() ||
        line.getQuantity() < 1 ||
        pricing.price(p).signum() <= 0 ||
        line.getQuantity() > p.getStock()
      ) throw new ResponseStatusException(CONFLICT);
      var i = new OrderItem();
      i.product = p;
      i.price = pricing.price(p);
      i.quantity = line.getQuantity();
      i.title = p.getTitle();
      i.sku = p.sku;
      o.items.add(i);
      o.subtotal = o.subtotal.add(
        i.price.multiply(BigDecimal.valueOf(i.quantity))
      );
    }
    if (o.items.isEmpty()) throw new ResponseStatusException(BAD_REQUEST);
    if (d.code != null && !d.code.isBlank()) o.coupon = coupons
      .findByCode(d.code)
      .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST));
    o.total = pricing.total(o.subtotal, o.coupon);
    if (
      d.expectedTotal != null && d.expectedTotal.compareTo(o.total) != 0
    ) throw new ResponseStatusException(
      CONFLICT,
      "The cart total changed. Review your cart."
    );
    if (
      o.total.compareTo(BigDecimal.ONE) < 0
    ) throw new ResponseStatusException(BAD_REQUEST);
    if (o.coupon != null) o.coupon.uses++;
    event(o, "PENDING", j.getSubject());
    orders.saveAndFlush(o);
    o.payment.keyId = gateway.key();
    o.payment.gatewayOrder = gateway.create(o);
    return checkout(o);
  }

  Object checkout(ShopOrder o) {
    if (
      !gateway.key().equals(o.payment.keyId) || !o.status.equals("PENDING")
    ) throw new ResponseStatusException(CONFLICT);
    if (o.payment.awaitingCapture != null) throw new ResponseStatusException(
      CONFLICT,
      "Payment awaiting confirmation. Refresh the order."
    );
    for (var item : o.items) {
      if (
        !item.product.isAvailable() || item.product.getStock() < item.quantity
      ) throw new ResponseStatusException(
        CONFLICT,
        "Item unavailable. Review your cart."
      );
    }
    return Map.of(
      "key",
      gateway.key(),
      "order_id",
      o.payment.gatewayOrder,
      "number",
      o.number,
      "amount",
      gateway.amount(o),
      "currency",
      "INR"
    );
  }

  @PostMapping("/payments/{number}/retry")
  public Object retry(
    @AuthenticationPrincipal Jwt j,
    @PathVariable String number
  ) {
    return checkout(owned(number, j));
  }

  record Proof(
    @NotBlank String razorpay_payment_id,
    @NotBlank String razorpay_signature
  ) {
    @Override
    public String toString() {
      return "Checkout proof [redacted]";
    }
  }

  @PostMapping("/payments/{number}/verify")
  public ShopOrder verify(
    @AuthenticationPrincipal Jwt j,
    @PathVariable String number,
    @Valid @RequestBody Proof d
  ) {
    var o = owned(number, j);
    if (
      !gateway.key().equals(o.payment.keyId)
    ) throw new ResponseStatusException(CONFLICT);
    gateway.verify(
      (o.payment.gatewayOrder + "|" + d.razorpay_payment_id).getBytes(
        java.nio.charset.StandardCharsets.UTF_8
      ),
      d.razorpay_signature,
      false
    );
    if (o.payment.gatewayPayment == null) reconcile(o, d.razorpay_payment_id);
    else if (
      !o.payment.gatewayPayment.equals(d.razorpay_payment_id)
    ) throw new ResponseStatusException(CONFLICT);
    return o;
  }

  private void reconcile(ShopOrder o, String id) {
    var payment = gateway.fetch(id);
    if (
      payment == null || !id.equals(payment.path("id").asString(""))
    ) throw new ResponseStatusException(CONFLICT);
    capture(o, payment);
  }

  @PostMapping("/payments/{number}/refresh")
  public ShopOrder refresh(
    @AuthenticationPrincipal Jwt j,
    @PathVariable String number
  ) {
    var o = owned(number, j);
    if (
      !gateway.key().equals(o.payment.keyId)
    ) throw new ResponseStatusException(CONFLICT);
    if (
      o.payment.gatewayPayment == null && o.payment.awaitingCapture != null
    ) reconcile(o, o.payment.awaitingCapture);
    return o;
  }

  @PostMapping("/payments/webhook")
  public void hook(
    @RequestBody byte[] raw,
    @RequestHeader("X-Razorpay-Signature") String sig,
    @RequestHeader(
      value = "X-Razorpay-Event-Id",
      required = false
    ) String eventId
  ) {
    gateway.verify(raw, sig, true);
    // The raw body was authenticated before parsing. Some test senders omit the event ID.
    String delivery =
      eventId == null || eventId.isBlank()
        ? "signature:" + sig.toLowerCase(Locale.ROOT)
        : eventId;
    if (delivery.length() > 255) throw new ResponseStatusException(BAD_REQUEST);
    tools.jackson.databind.JsonNode root;
    try {
      root = json.readTree(raw);
    } catch (tools.jackson.core.JacksonException e) {
      throw new ResponseStatusException(BAD_REQUEST);
    }
    if (root == null || !root.isObject()) throw new ResponseStatusException(
      BAD_REQUEST
    );
    var type = root.path("event").asString("");
    if (type.startsWith("refund.")) {
      var r = root.at("/payload/refund/entity");
      var id = r.path("payment_id").asString("");
      orders
        .numberForPayment(id)
        .flatMap(orders::findLockedByNumber)
        .ifPresent(o -> {
          if (!o.payment.events.add(delivery)) return;
          if (r.path("id").asString("").equals(o.payment.refundId)) refundState(
            o,
            r
          );
        });
      return;
    }
    if (
      !List.of("payment.captured", "payment.failed", "order.paid").contains(
        type
      )
    ) return;
    var p = root.at("/payload/payment/entity");
    var o = orders
      .numberForGatewayOrder(p.path("order_id").asString(""))
      .flatMap(orders::findLockedByNumber)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    if (
      !gateway.key().equals(o.payment.keyId)
    ) throw new ResponseStatusException(CONFLICT);
    if (!o.payment.events.add(delivery)) return;
    if (type.equals("payment.failed")) {
      if (
        !"failed".equals(p.path("status").asString(""))
      ) throw new ResponseStatusException(BAD_REQUEST);
      failed(o.payment, p.path("id").asString(""));
    } else {
      if (
        !"captured".equals(p.path("status").asString(""))
      ) throw new ResponseStatusException(CONFLICT);
      capture(o, p);
    }
  }

  void adjust(ShopOrder o, int sign) {
    for (var line : o.items) {
      var p = products.findLockedById(line.product.getId()).orElseThrow();
      int delta = sign * line.quantity;
      p.setStock(Math.addExact(p.getStock(), delta));
      p.sold -= delta;
      var t = new InventoryTransaction();
      t.delta = delta;
      t.product = p;
      t.balance = p.getStock();
      t.reason = o.number;
      stock.save(t);
    }
  }

  private void failed(Payment pay, String id) {
    if (id.isBlank()) throw new ResponseStatusException(BAD_REQUEST);
    if (pay.gatewayPayment != null) return;
    pay.failures.add(id);
    if (pay.awaitingCapture == null || id.equals(pay.awaitingCapture)) {
      pay.status = "FAILED";
      pay.awaitingCapture = null;
    }
  }

  void capture(ShopOrder o, tools.jackson.databind.JsonNode p) {
    var pay = o.payment;
    String id = p.path("id").asString("");
    if (
      id.isBlank() || !p.path("amount").isIntegralNumber()
    ) throw new ResponseStatusException(BAD_REQUEST);
    if (
      !pay.gatewayOrder.equals(p.path("order_id").asString("")) ||
      !p.path("currency").asString("").equals("INR") ||
      p.path("amount").asLong() != gateway.amount(o)
    ) throw new ResponseStatusException(CONFLICT);
    if (pay.gatewayPayment != null) return;
    String status = p.path("status").asString("");
    if ("failed".equals(status)) {
      failed(pay, id);
      return;
    }
    if (!"captured".equals(status)) {
      if (
        !Set.of("authorized", "created").contains(status)
      ) throw new ResponseStatusException(CONFLICT);
      pay.awaitingCapture = id;
      pay.status = "AWAITING_CAPTURE";
      return;
    }
    if (
      p.has("captured") && !p.path("captured").asBoolean(false)
    ) throw new ResponseStatusException(CONFLICT);
    pay.awaitingCapture = null;
    pay.gatewayPayment = id;
    pay.paidAt = Instant.now();
    pay.method = p.path("method").asString("");
    pay.status = "PAID";
    if (
      !o.status.equals("PENDING") ||
      o.items.stream().anyMatch(i -> {
        var product = products.findLockedById(i.product.getId()).orElseThrow();
        return !product.isAvailable() || product.getStock() < i.quantity;
      })
    ) {
      event(o, "CANCELLED", "Refund required");
      return;
    }
    adjust(o, -1);
    event(o, "CONFIRMED", "Razorpay");
    for (var i : o.items)
      cart
        .findByCartIdAndProductId(o.customer.getId(), i.product.getId())
        .ifPresent(c -> {
          if (c.getQuantity() <= i.quantity) cart.delete(c);
          else c.setQuantity(c.getQuantity() - i.quantity);
        });
  }

  @PutMapping("/orders/{number}")
  public void customer(
    @AuthenticationPrincipal Jwt j,
    @PathVariable String number,
    @RequestParam String status,
    @RequestParam(defaultValue = "") String reason
  ) {
    var o = owned(number, j);
    if (
      !Set.of("CANCELLED", "RETURN_REQUESTED").contains(status)
    ) throw new ResponseStatusException(FORBIDDEN);
    if (status.equals("RETURN_REQUESTED")) {
      if (
        reason.isBlank() || reason.length() > 250
      ) throw new ResponseStatusException(BAD_REQUEST);
      var r = new ReturnRequest();
      r.purchase = o;
      r.reason = reason;
      returns.save(r);
      o.returnReason = reason;
    }
    change(o, status, j.getSubject());
  }

  @PutMapping("/admin/orders/{number}")
  public void admin(
    @AuthenticationPrincipal Jwt j,
    @PathVariable String number,
    @RequestParam String status
  ) {
    change(
      orders.findLockedByNumber(number).orElseThrow(),
      status,
      j.getSubject()
    );
  }

  void change(ShopOrder o, String status, String actor) {
    var allowed = switch (o.status) {
      case "PENDING" -> List.of("CANCELLED");
      case "CONFIRMED" -> List.of("PROCESSING", "CANCELLED");
      case "PROCESSING" -> List.of("SHIPPED", "CANCELLED");
      case "SHIPPED" -> List.of("OUT_FOR_DELIVERY");
      case "OUT_FOR_DELIVERY" -> List.of("DELIVERED");
      case "DELIVERED" -> List.of("RETURN_REQUESTED");
      case "RETURN_REQUESTED" -> List.of("RETURNED");
      default -> List.<String>of();
    };
    if (!allowed.contains(status)) throw new ResponseStatusException(CONFLICT);
    if (status.equals("CANCELLED") || status.equals("RETURNED")) {
      if (o.payment.status.equals("PAID")) adjust(o, 1);
      if (o.coupon != null) o.coupon.uses--;
    }
    event(o, status, actor);
  }

  void refundState(ShopOrder o, tools.jackson.databind.JsonNode r) {
    if ("REFUNDED".equals(o.payment.status)) return;
    o.payment.refundStatus = r.get("status").asString();
    if ("processed".equals(o.payment.refundStatus)) o.payment.status =
      "REFUNDED";
  }

  @PostMapping("/admin/payments/{number}/refund")
  public void refund(@PathVariable String number) {
    var o = orders.findLockedByNumber(number).orElseThrow();
    if (
      !gateway.key().equals(o.payment.keyId) ||
      !Set.of("CANCELLED", "RETURNED").contains(o.status) ||
      !"PAID".equals(o.payment.status) ||
      o.payment.refundId != null
    ) throw new ResponseStatusException(CONFLICT);
    var r = gateway.refund(o);
    o.payment.refundId = r.get("id").asString();
    refundState(o, r);
  }
}
