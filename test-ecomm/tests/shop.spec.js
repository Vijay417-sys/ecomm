import { test, expect } from "@playwright/test";
import { createHmac } from "node:crypto";
test.use({ baseURL: "http://127.0.0.1:15175" });
test("admin catalog, buyer checkout and fulfillment", async ({ page: p }) => {
  test.setTimeout(60000);
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  p.on("response", (r) => {
    if (r.status() >= 400) errors.push(r.url() + " " + r.status());
  });
  p.on("console", (m) => {
    if (m.type() === "error") errors.push(m.text());
  });
  p.on("dialog", (d) => d.accept());
  const id = Date.now(),
    title = "Cable" + id,
    email = id + "@example.org",
    password = process.env.QA_PASSWORD;
  const button = (name) =>
    p
      .getByRole("button", { name, exact: true })
      .first()
      .click({ timeout: 5000 });
  const field = (name, v) =>
    p.locator('[name="' + name + '"]').fill(v, { timeout: 5000 });
  async function login(email) {
    const isAdmin = email === "browser@example.org";
    await p.goto(isAdmin ? "/admin/login" : "/login");
    await field("email", email);
    await field("password", password);
    await button(isAdmin ? "Admin sign in" : "Sign in");
  }
  await login("browser@example.org");
  await expect(p).toHaveURL(/admin$/);
  await p.goto("/admin/categories");
  await button("Add new");
  await field("name", "Group" + id);
  await button("Save");
  await expect(p.getByRole("status")).toContainText("Saved");
  await p.goto("/admin/products");
  await button("Add new");
  for (const [k, v] of Object.entries({
    title,
    sku: title,
    brand: "Example",
    stock: "4",
    price: "150",
    description: "USB Cable",
  }))
    await field(k, v);
  await p.locator("[type=file]").setInputFiles({
    name: "test.png",
    mimeType: "image/png",
    buffer: Buffer.from(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
      "base64",
    ),
  });
  await expect(p.locator("textarea")).toHaveValue(/images/);
  await button("Save");
  await expect(p.getByText(title, { exact: true })).toBeVisible();
  await button("Sign out");
  await p.goto("/register");
  await field("name", "Shopper");
  await field("email", email);
  await field("password", password);
  await field("confirm", password);
  await button("Create account");
  await expect(p).toHaveURL(/registered/);
  await login(email);
  await expect(p).toHaveURL(/home$/);
  await p.goto("/admin");
  await expect(p).toHaveURL(/home$/);
  await p.setViewportSize({ width: 375, height: 750 });
  await field("q", title);
  await button("Search");
  await expect(p.getByText(title, { exact: true })).toBeVisible();
  expect(
    await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
  ).toBeTruthy();
  await expect
    .poll(() =>
      p
        .locator("article img")
        .first()
        .evaluate((i) => i.naturalWidth),
    )
    .toBeGreaterThan(0);
  await button("♡ Save");
  await expect(p.getByText("♥ Remove")).toBeVisible();
  await p.goto("/wishlist");
  await button("Add to cart");
  await expect(p.getByText("Cart (1)")).toBeVisible();
  await p.goto("/cart");
  await button("+");
  await expect(p.getByText(/Total ₹2/)).toBeVisible();
  await p.getByText("Checkout →").click();
  await field("details", "1 Test Lane");
  await button("Save address");
  await p.route("https://checkout.razorpay.com/**", (r) =>
    r.fulfill({
      contentType: "application/javascript",
      body: "window.Razorpay=class{constructor(d){this.d=d} open(){window.sim=this.d;this.d.modal.ondismiss()}}",
    }),
  );
  await button("Pay ₹2");
  await expect(p.getByText(/PENDING/).first()).toBeVisible();
  await expect(p.getByText(/Checkout cancelled/)).toBeVisible();
  await expect(p.getByText("Cart (2)")).toBeVisible();
  const firstOrder = await p.evaluate(() => window.sim.order_id);
  await p.evaluate(() => {
    window.Razorpay = class {
      on(event, callback) {
        if (event === "payment.failed") this.fail = callback;
      }
      open() {
        this.fail();
      }
    };
  });
  await button("Retry payment");
  await expect(p.getByText(/Payment failed\. Retry/)).toBeVisible();
  await expect(p.getByText("Cart (2)")).toBeVisible();
  await p.evaluate(() => {
    window.Razorpay = class {
      constructor(d) {
        window.sim = d;
      }
      open() {
        window.retryReady = true;
      }
    };
  });
  await button("Retry payment");
  await p.waitForFunction(() => window.retryReady);
  const order = await p.evaluate(() => window.sim.order_id),
    payment = order.replace("order_", "pay_");
  expect(order).toBe(firstOrder);
  const signature = createHmac("sha256", process.env.RAZORPAY_KEY_SECRET)
    .update(order + "|" + payment)
    .digest("hex");
  await p.evaluate((proof) => window.sim.handler(proof), {
    razorpay_payment_id: payment,
    razorpay_signature: signature,
  });
  await expect(p.getByText(/CONFIRMED/).first()).toBeVisible();
  await expect(p.getByText("Cart (0)")).toBeVisible();
  await p.goto("/orders");
  await expect(p.getByText(/PAID/).first()).toBeVisible();
  await button("Sign out");
  await login("browser@example.org");
  await expect(p).toHaveURL(/admin$/);
  await p.goto("/admin/orders");
  await button("PROCESSING");
  await expect(
    p
      .locator("article")
      .filter({ hasText: email })
      .locator("strong")
      .filter({ hasText: "PROCESSING" }),
  ).toBeVisible();
  await p.goto("/admin/customers");
  await p.getByPlaceholder("Search customers").fill(email);
  await button("Toggle access");
  await expect(p.getByText(/Disabled/)).toBeVisible();
  await p.goto("/admin/reports");
  await expect(p.getByText("Export CSV")).toBeVisible();
  expect(errors).toEqual([]);
});
