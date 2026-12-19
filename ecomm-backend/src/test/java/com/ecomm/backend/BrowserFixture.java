package com.ecomm.backend;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import com.ecomm.backend.service.*;
import java.util.*;
import org.springframework.context.annotation.*;
import tools.jackson.databind.*;

@Configuration
@Profile("browser & test & !prod & !live")
public class BrowserFixture {

  @Bean
  @Primary
  Razorpay simulated(
    org.springframework.core.env.Environment env,
    ObjectMapper json
  ) {
    return new Razorpay(env) {
      private final Map<String, Long> amounts =
        new java.util.concurrent.ConcurrentHashMap<>();

      @Override
      public String create(ShopOrder o) {
        String id = "order_" + o.number;
        amounts.put(id, amount(o));
        return id;
      }

      @Override
      public JsonNode fetch(String id) {
        var order = id.replace("pay_", "order_");
        return json.valueToTree(
          Map.of(
            "id",
            id,
            "order_id",
            order,
            "amount",
            amounts.get(order),
            "currency",
            "INR",
            "method",
            "upi",
            "status",
            "captured"
          )
        );
      }
    };
  }

  @Bean
  org.springframework.boot.CommandLineRunner admin(
    UserRepository users,
    RegistrationService registration,
    @org.springframework.beans.factory.annotation.Value(
      "${QA_PASSWORD}"
    ) String password
  ) {
    return args -> {
      String email = "browser@example.org";
      if (!users.existsByEmail(email)) {
        registration.register(
          new com.ecomm.backend.dto.RegisterRequest("Browser", email, password)
        );
        var u = users.findByEmail(email).orElseThrow();
        u.setRole(com.ecomm.backend.enums.Role.ADMIN);
        users.save(u);
      }
    };
  }
}
