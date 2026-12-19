# Running the home and authentication flows

## VS Code
Open test-ecomm in a terminal:
```sh
npm install
npm run dev
```
Open http://localhost:5173/. Keep Vite running: its existing /api proxy forwards to localhost:5050. Production hosting must also proxy /api and serve index.html for client routes.

## STS and local email
1. Start MySQL and create ecommerce_db if absent.
2. Start a local Mailpit SMTP inbox (no real credentials):
   `docker run --rm --name ecomm-mail -p 1025:1025 -p 8025:8025 axllent/mailpit`
3. Import ecomm-backend as an Existing Maven Project. Select JDK 21; run Maven > Update Project.
4. In Run Configurations > Spring Boot App > Environment set DB_USER, DB_PASSWORD, JWT_SECRET_BASE64 (a base64-encoded random key of at least 32 bytes), SMTP_HOST=localhost, SMTP_PORT=1025, SMTP_AUTH=false, SMTP_STARTTLS=false, SMTP_FROM=no-reply@ecomm.local, FRONTEND_URL=http://localhost:5173.
5. Run EcommBackendApplication on its configured port 5050. Hibernate update creates the reset table.
6. To grant admin access to an existing account, update its role in the `users` table. For example, replace the email below with the account's email:
   ```sql
   UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
   SELECT email, role FROM users WHERE email = 'admin@example.com';
   ```
   Confirm the query shows `ADMIN`. Registration intentionally creates regular `USER` accounts; do not grant admin access based only on a client-side check.
7. Open http://localhost:8025 to read reset emails. For real SMTP, supply SMTP_USERNAME, SMTP_PASSWORD, SMTP_HOST, SMTP_PORT, SMTP_AUTH and SMTP_STARTTLS through environment variables only.
8. Run Maven test from STS or `mvn test` in ecomm-backend.

## Manual verification
- In a fresh tab open /. Categories use the existing Fake Store catalog and its actual category labels/images.
- Click a category as a guest: Login appears. Register through Create account, then sign in; the selected category listing should open.
- Sign out; paste /product?category=electronics directly: Login must appear.
- Open Sign in from the navbar: successful login goes to /home.
- Submit incorrect credentials; confirm an error and re-enabled button. Register an existing email; confirm duplicate-email message. Try mismatched password confirmation.
- Request resets for registered and unregistered addresses; confirm identical confirmation text. Open the registered user's Mailpit link, submit matching passwords, and sign in with the new password. The old password and reused reset link must fail. A link older than 15 minutes must fail.
- Confirm normal catalog, product details, cart and wishlist still operate.
- Try /login?next=https://example.com: successful login must stay at /home.

Reset tokens are random 256-bit values, stored only as SHA-256 hashes, expire after 15 minutes and are consumed transactionally under a database lock. Email links use URL fragments to keep raw tokens out of HTTP request URLs. API responses never include reset tokens. Existing JWTs retain their original 15-minute lifetime after a password change.

## Verification in this workspace
- Frontend production build passed.
- Backend tests could not run: Maven Central DNS resolution failed while resolving the existing Spring Boot 4.2.0 parent. The Maven wrapper also encountered filesystem restrictions.
- No backend was reachable on localhost:5050, so database/SMTP integration and browser end-to-end flows were not verified here. Run the checklist above with STS, MySQL and Mailpit.
