package com.ecomm.backend.config;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.enums.Role;
import com.ecomm.backend.repository.*;

@org.springframework.stereotype.Component
@org.springframework.core.annotation.Order(0)
@lombok.RequiredArgsConstructor
public class AccountSetup
  implements org.springframework.boot.CommandLineRunner
{

  private final RoleRepository roles;
  private final UserRepository users;
  private final CartRepository carts;
  private final WishlistRepository lists;

  @org.springframework.transaction.annotation.Transactional
  public void run(String... args) {
    for (Role role : Role.values())
      if (!roles.existsById(role)) roles.save(new AccountRole(role));
    if (
      carts.count() != users.count() || lists.count() != users.count()
    ) for (User u : users.findAll()) {
      if (!carts.existsById(u.getId())) carts.save(new Cart(u));
      if (!lists.existsById(u.getId())) lists.save(new Wishlist(u));
    }
  }
}
