# Everyday Finds • implementation and operations

The local QA run used a disposable MySQL 8.4 database, Java 21, Node 24 and Chromium. No AWS resources or third-party payments were created. The existing MySQL service denied the local account access. Do not point automatic schema updates at an unreviewed existing database.

## Run locally

1. Provision a fresh empty MySQL database and dedicated local account with DDL rights for development. In the backend process environment set DB_URL (for example jdbc:mysql://localhost:3306/ecommerce_db), DB_USER, DB_PASSWORD, JWT_SECRET_BASE64 (generate privately with openssl rand -base64 32), SPRING_PROFILES_ACTIVE=test, FRONTEND_URL=http://localhost:5173. Set UPLOAD_DIR to a persistent writable directory or use the default uploads directory. Do not commit environment files.
2. From the project root run `mvn -f ecomm-backend/pom.xml spring-boot:run`. Check http://localhost:5050/api/health. Development uses JPA schema update. The catalog starts empty.
3. Run `npm ci --prefix test-ecomm` then `npm --prefix test-ecomm run dev`. Open http://localhost:5173. The Vite proxy uses port 5050 unless API_PROXY overrides it. For a separate hosted API set VITE_API_URL to the HTTPS origin without /api or a trailing slash. This is public build configuration.
4. Register a user. A database administrator should verify the account owner's identity and ID out of band. In a restricted MySQL session promote only that verified account using a parameterized update equivalent to `UPDATE users SET role='ADMIN', session_version=session_version+1 WHERE id=? AND email=? AND role='USER'`. Verify exactly one changed row. Sign in at /admin/login. Create an active category and product with stock and an image. A featured product appears on the home page. Use a different regular account to test checkout.
5. For reset mail configure SMTP_HOST, SMTP_PORT, SMTP_USERNAME, SMTP_PASSWORD, SMTP_AUTH, SMTP_STARTTLS and SMTP_FROM. Default local mail target is port 1025. JWTs expire in 15 minutes. Session storage survives a reload within the same tab.

### Razorpay

Set RAZORPAY_TEST_KEY_ID, RAZORPAY_TEST_KEY_SECRET and RAZORPAY_TEST_WEBHOOK_SECRET privately in the backend process. Checkout stays unavailable until all three are set. Never use a VITE_ prefix for secrets. Configure automatic capture and a test webhook to https://YOUR_API_HOST/api/payments/webhook for payment.captured, order.paid, payment.failed, refund.processed and refund.failed. A local-only server cannot receive hosted callbacks. Use a controlled HTTPS staging endpoint.

The test profile charges 100 paise per unit regardless of regular price. Coupons are disabled there. For ordinary pricing, a valid discount is capped at its maximum and leaves at least ₹1 payable. Pending orders reserve coupon usage until cancelled. The browser sends item identifiers and quantity. The server snapshots titles, SKUs, quantities, delivery address and prices. Replayed checkout requests with the same requestId resolve to the same order. The backend checks HMAC-SHA256 over its gateway order ID and the supplied payment ID, then fetches the payment. Webhooks are verified over the original bytes. A captured INR payment must match the expected order and amount. Order locking and the recorded payment ID prevent repeat deductions. Stock is checked at checkout and capture. A late capture without stock or after cancellation needs an admin refund. Cancel or complete the return before initiating a full refund. Reconcile timeouts and failed refunds in the gateway dashboard before any further attempt.

Hosted acceptance remains open. Verify success, decline, dismissal, retry, delayed and repeated webhooks, incorrect signatures, concurrent last-unit sales and a full refund in the test dashboard. Compare payment IDs, order history and inventory. See [Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/) and [webhook verification](https://razorpay.com/docs/webhooks/validate-test/).

Production pricing uses stored regular prices. Real payments require merchant activation, KYC, approved methods, separate production database and JWT secret, profiles prod,live, ALLOW_LIVE=true and the three matching RAZORPAY_LIVE_ variables. Do not enable these for the two-day simulation. No real payment was tested.

## Changes and data model

See [the checklist](CHECKLIST.md) for initial issues. [OpenAPI](deploy/openapi.json) lists routes, body fields, authorization and parameters. Import it in an OpenAPI viewer. The file is a route reference with limited response schemas.

- Backend changes under ecomm-backend/src/main/java/com/ecomm/backend include updated User, Product, CartItem, authentication, security, cart and admin code. Added AccountSetup, RateLimit, ShopController, PaymentController, ImageController, Errors, Pricing, Razorpay and the domain entities and repositories represented below. Maven, properties and tests changed. New BrowserFixture is confined to test sources.
- In test-ecomm/src the router, navbar, login, storefront, cards, cart, wishlist and existing admin screens now use the application backend. New shop.js, payment.js, sales.js, Account.jsx and Manage.jsx handle shared data, Checkout, analytics, addresses, profiles, orders, catalog management and inventory history. The admin order and payment views support search, date and status filters, fulfillment, returns and refunds. Inventory changes are made via product editing. Product deletion archives the product. Used coupons are disabled on deletion. Category deletion is blocked for linked products.
- Reports use database-backed API results and aggregate UTC dates in the browser. Weeks start Monday. Revenue includes PAID records until refunded. Products CSV includes inventory and units sold. Transactions CSV includes payment and order status. User search and most noncatalog admin filters operate on fetched lists. This approach is intended for small datasets.
- Additional files include test-ecomm/tests/shop.spec.js, package files, Vite config, amplify.yml and deploy/. The old ZIP is not the current source.

```mermaid
erDiagram
 account_role ||--o{ users : grants
 users ||--o{ password_reset : requests
 users ||--o{ address : owns
 users ||--|| cart : owns
 cart ||--o{ cart_items : contains
 products ||--o{ cart_items : references
 users ||--|| wishlist : owns
 wishlist ||--o{ wishlist_item : contains
 products ||--o{ wishlist_item : references
 users ||--o{ cart_activity : legacy
 products ||--o{ cart_activity : legacy
 category ||--o{ products : groups
 products ||--o{ product_image : displays
 products ||--o{ inventory_transaction : changes
 users ||--o{ shop_order : places
 coupon o|--o{ shop_order : discounts
 shop_order ||--o{ order_item : snapshots
 products ||--o{ order_item : references
 shop_order ||--|| payment : receives
 payment ||--o{ payment_failures : attempts
 shop_order ||--o{ audit_log : transitions
 shop_order ||--o| return_request : receives
```

## Verification

- `mvn -f ecomm-backend/pom.xml package` passed two JUnit tests with H2, including registration, login, admin denial, catalog creation, cart stock rejection, order calculations, duplicate order submission and captured event replay, cancellation, coupon rules and positive and negative signature checks. The HTTP workflow mocks the gateway. HMAC checks run separately.
- `npm --prefix test-ecomm run lint` and `npm --prefix test-ecomm run build` passed.
- JavaScript Playwright passed one combined Chromium journey using MySQL and a test-only simulated gateway. It exercises admin sign-in, category and product creation, PNG upload, buyer registration and login, unauthorized admin redirect, mobile search, image load, wishlist, cart updates, address creation, dismissal and retry, signed callback, confirmation, order history, processing, disabling a customer and loading reports. It checks page errors, error responses, console errors and mobile catalog overflow.
- To reproduce, use an empty disposable database, the local environment above with SPRING_PROFILES_ACTIVE=test,browser, FRONTEND_URL=http://127.0.0.1:15175, QA_PASSWORD (random, at least eight characters), RAZORPAY_TEST_KEY_ID=rzp_test_fixture and two random disposable test secrets. Use no merchant credentials. Start `mvn -f ecomm-backend/pom.xml spring-boot:test-run -Dspring-boot.run.arguments=--server.port=15052`. Wait for /api/health. Run `API_PROXY=http://127.0.0.1:15052 npm --prefix test-ecomm run dev -- --host 127.0.0.1 --port 15175 --strictPort`. Install the Playwright Chromium browser if needed. In the browser test process supply only QA_PASSWORD and the same disposable RAZORPAY_TEST_KEY_SECRET. Run `npm --prefix test-ecomm run e2e`. This fixture creates an administrator in the disposable database. Never deploy test classes or reuse this database.
- The generated baseline was imported on isolated MySQL and the production profile started with schema validation and test pricing off. The original database, SMTP, hosted gateway, AWS, full CRUD combinations, role changes, return/refund cycle and concurrency under load remain unverified. No full security audit was conducted.

## AWS staging and rollback

1. After explicit approval, prepare a Lightsail Linux instance with Java 21 and MySQL 8.4. Restrict SSH to your IP. Allow public TCP 80 and 443 only for web traffic. Bind MySQL to loopback and keep 3306 and 5050 private. Use a dedicated database and credentials. Tag temporary resources and record their region and deletion time.
2. Apply [V1](deploy/V1__mysql.sql) once to a fresh empty database using a migration account. It is generated from the JPA-created schema and contains no rows. Record the checksum. Grant the runtime account SELECT, INSERT, UPDATE and DELETE on that schema. Production and staging validate the schema. For existing data, back up and rehearse a separate reviewed delta migration, including roles, cart and wishlist parents, category mapping, user defaults and historical timestamps. Never run this fresh baseline over existing data.
3. Build the JAR as above. Create a restricted shop system user, /opt/shop and writable /var/lib/shop. Install the JAR as /opt/shop/shop.jar and [shop.service](deploy/shop.service) under /etc/systemd/system. Put backend environment values in root-only /etc/shop.env with UPLOAD_DIR=/var/lib/shop, SPRING_PROFILES_ACTIVE=staging,test and the exact Amplify HTTPS origin for FRONTEND_URL. Configure [Caddy](deploy/Caddyfile) with API_HOST set in Caddy's service environment to a DNS name pointing to the instance. Enable both services and inspect journalctl -u shop. Check HTTPS, certificate renewal and /api/health. Keep logs free of secrets. Configure per-IP throttling at the proxy for public traffic.
4. For a repository rooted here use [amplify.yml](amplify.yml). If the repository root is above reactp, adjust build paths before connecting. Publish only the frontend build, set VITE_API_URL to the API HTTPS origin and configure [Amplify SPA rewrites](https://docs.aws.amazon.com/amplify/latest/userguide/redirects.html) to serve index.html on client routes. Verify a direct refresh of /product and /admin/orders, CORS preflight, sign-in, the test banner, ₹1 per unit and webhook delivery. Restrict the staging site to testers.
5. Keep the last known-good JAR, frontend build and an encrypted database and uploads backup. To roll back, suspend checkout, reconcile pending payments, restore the compatible application versions and validate health. Rehearse schema rollback on a clone and reconcile any writes since backup before restoring data.

### Two-day teardown

- Day one: verify billing alerts, region, firewall, test keys, two-unit ₹2 checkout and failed/retried payments. Record order and gateway IDs.
- Day two: stop new checkouts, reconcile pending payments and refunds, export required reports, disable webhook delivery and revoke disposable secrets.
- Remove the Amplify app, temporary DNS records and temporary credentials. Delete the test Lightsail instance, separate databases, snapshots, disks and static IPs created for this test as appropriate. Check other regions and billing afterward. [Lightsail billing](https://docs.aws.amazon.com/lightsail/latest/userguide/amazon-lightsail-frequently-asked-questions-faq-billing-and-account-management.html) continues for stopped instances. Keep your source repository and unrelated resources intact.
