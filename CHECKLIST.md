# Delivery checklist
- [x] Inspect sources, JPA mappings and build. Local MySQL socket unavailable. Admin users references an undeclared repository, cart constructor missing, entities expose password hashes, catalog external, cart volatile, admin statistics and reports disconnected.
- [x] Repair compilation and identity boundaries
- [x] Persist catalog, cart, wishlist, addresses, orders and audit history
- [x] Connect storefront and admin routes
- [ ] Verify hosted Razorpay orders, captures, retries, refunds and inventory
- [x] Test with isolated MySQL, JUnit and Playwright
- [x] Document deployment, migration and teardown

- [x] Local payment simulation, signature checks, idempotent submission and duplicate capture test
- [ ] Verify SMTP delivery, gateway webhooks, refunds and the existing database upgrade
- [ ] AWS acceptance after explicit approval
See [project handoff](HANDOFF.md).
